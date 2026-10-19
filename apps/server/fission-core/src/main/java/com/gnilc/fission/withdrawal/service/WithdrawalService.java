package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.setting.service.WithdrawalSubmissionWindow;
import com.gnilc.fission.withdrawal.WithdrawalAmountRules;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;

@Service
public class WithdrawalService {
    private final CustomerContextService customerContextService;
    private final CustomerService customerService;
    private final CustomerPaymentPasswordService paymentPasswordService;
    private final WithdrawalAccountService withdrawalAccountService;
    private final PaymentBankService paymentBankService;
    private final WithdrawalAmountOptionService withdrawalAmountOptionService;
    private final SettingService settingService;
    private final WithdrawalRecordService withdrawalRecordService;
    private final CustomerBalanceMovementService balanceMovements;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public WithdrawalService(
            CustomerContextService customerContextService,
            CustomerService customerService,
            CustomerPaymentPasswordService paymentPasswordService,
            WithdrawalAccountService withdrawalAccountService,
            PaymentBankService paymentBankService,
            WithdrawalAmountOptionService withdrawalAmountOptionService,
            SettingService settingService,
            WithdrawalRecordService withdrawalRecordService,
            CustomerBalanceMovementService balanceMovements,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.customerContextService = customerContextService;
        this.customerService = customerService;
        this.paymentPasswordService = paymentPasswordService;
        this.withdrawalAccountService = withdrawalAccountService;
        this.paymentBankService = paymentBankService;
        this.withdrawalAmountOptionService = withdrawalAmountOptionService;
        this.settingService = settingService;
        this.withdrawalRecordService = withdrawalRecordService;
        this.balanceMovements = balanceMovements;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    // Customer serialization plus fresh reads avoids an earlier RR snapshot bypassing the daily limit.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WithdrawalVo submit(WithdrawalSubmitDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.request.required"));
        CustomerBo sessionCustomer = customerContextService.requireCurrentCustomer();
        // ADR-0037 requires the locked Customer as the eligibility source before a Withdrawal exists.
        CustomerBo customer = customerService.getCustomer(sessionCustomer.getId(), true);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        Preconditions.checkCondition(Boolean.TRUE.equals(customer.getEverPurchasedProduct()),
                i18nMessageService.get("system.withdrawal.eligibility.required"));
        WithdrawalAccountBo account = withdrawalAccountService.getByCustomerId(customer.getId());
        Preconditions.checkCondition(account != null,
                i18nMessageService.get("system.withdrawal.account.unavailable"));
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        PaymentBankBo bank = paymentBankService.getById(account.getPaymentBankId());
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.withdrawal.notFound"));
        Preconditions.checkCondition(Boolean.TRUE.equals(bank.getEnabled()),
                i18nMessageService.get("system.payment.bank.withdrawal.disabled"));
        Preconditions.checkCondition(paymentBankService.hasEnabledTransferChannel(bank.getId()),
                i18nMessageService.get("system.payment.bank.withdrawal.unsupported"));
        BigDecimal amount;
        try {
            amount = WithdrawalAmountRules.parse(dto.getAmount());
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.withdrawal.amount.invalid"), exception);
        }
        WithdrawalAmountOptionBo option = withdrawalAmountOptionService.getByAmount(amount);
        Preconditions.checkArgument(option != null,
                i18nMessageService.get("system.withdrawal.amount.unavailable"));
        WithdrawalSettings configuration = settingService.getWithdrawalSettings();
        Preconditions.checkCondition(configuration.getSubmissionWindow()
                        .isSubmissionAllowed(clock.instant()),
                i18nMessageService.get("system.withdrawal.submissionWindow.closed"));
        Preconditions.checkArgument(amount.compareTo(configuration.getMinAmount()) >= 0
                        && amount.compareTo(configuration.getMaxAmount()) <= 0,
                i18nMessageService.get("system.withdrawal.amount.range.invalid"));
        var submittedAt = clock.instant();
        var timeZone = configuration.getSubmissionWindow().getTimeZone();
        var submissionDay = submittedAt.atZone(timeZone).toLocalDate();
        long dailyApplications = withdrawalRecordService.countDailyApplications(
                customer.getId(), submissionDay.atStartOfDay(timeZone).toInstant(),
                submissionDay.plusDays(1).atStartOfDay(timeZone).toInstant());
        Preconditions.checkCondition(dailyApplications < configuration.getDailyLimit(),
                i18nMessageService.get("system.withdrawal.dailyLimit.reached"));
        BigDecimal fee = WithdrawalAmountRules.calculateFee(
                amount, configuration.getFeeRate());
        BigDecimal netAmount = amount.subtract(fee);
        Preconditions.checkArgument(netAmount.signum() > 0,
                i18nMessageService.get("system.withdrawal.netAmount.invalid"));
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setCreateTime(submittedAt);
        withdrawal.setCustomerId(customer.getId());
        withdrawal.setPaymentBankId(bank.getId());
        withdrawal.setAccountHolder(account.getAccountHolder());
        withdrawal.setAccountNumber(account.getAccountNumber());
        withdrawal.setRecipientDialCode(account.getDialCode());
        withdrawal.setRecipientPhone(account.getPhone());
        withdrawal.setBankName(bank.getName());
        withdrawal.setAmount(amount);
        withdrawal.setFee(fee);
        withdrawal.setNetAmount(netAmount);
        withdrawal.setStatus(WithdrawalStatus.PENDING);
        Preconditions.checkError(withdrawalRecordService.save(withdrawal),
                i18nMessageService.get("system.withdrawal.create.failed"));
        balanceMovements.apply(
                customer.getId(),
                LedgerType.WITHDRAWAL_HOLD,
                amount,
                withdrawal.getId().toString());
        return toVo(withdrawal);
    }

    public WithdrawalConfigVo getConfig() {
        WithdrawalSettings configuration = settingService.getWithdrawalSettings();
        WithdrawalConfigVo result = new WithdrawalConfigVo();
        result.setFeeRate(configuration.getFeeRate().setScale(2).toPlainString());
        result.setMinAmount(configuration.getMinAmount());
        result.setMaxAmount(configuration.getMaxAmount());
        WithdrawalSubmissionWindow window = configuration.getSubmissionWindow();
        result.setSubmissionWindowEnabled(window.isEnabled());
        result.setSubmissionWeekdays(window.getAllowedWeekdays());
        result.setSubmissionStart(window.getStartTime().toString());
        result.setSubmissionEnd(window.getEndTime().toString());
        result.setSubmissionAllowed(window.isSubmissionAllowed(clock.instant()));
        result.setAmounts(withdrawalAmountOptionService.getList().stream()
                .map(option -> option.getAmount())
                .filter(amount -> isWithinRange(amount, configuration))
                .toList());
        return result;
    }

    private boolean isWithinRange(
            BigDecimal amount,
            WithdrawalSettings configuration) {
        return amount.compareTo(configuration.getMinAmount()) >= 0
                && amount.compareTo(configuration.getMaxAmount()) <= 0;
    }

    public PageResult<WithdrawalVo> getPage(WithdrawalPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.query.required"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<WithdrawalBo> page = withdrawalRecordService.lambdaQuery()
                .eq(WithdrawalBo::getCustomerId, customer.getId())
                .in(dto.getStatuses() != null && !dto.getStatuses().isEmpty(),
                        WithdrawalBo::getStatus,
                        dto.getStatuses())
                .orderByDesc(WithdrawalBo::getCreateTime)
                .orderByDesc(WithdrawalBo::getId)
                .page(dto.getPage());
        return PageResult.of(page, page.getRecords().stream().map(this::toVo).toList());
    }

    public WithdrawalVo getDetail(Long id) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        WithdrawalBo withdrawal = withdrawalRecordService.lambdaQuery()
                .eq(WithdrawalBo::getId, id)
                .eq(WithdrawalBo::getCustomerId, customer.getId())
                .one();
        Preconditions.checkCondition(withdrawal != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        return toVo(withdrawal);
    }

    private void verifyPaymentPassword(CustomerBo customer, String paymentPassword) {
        Preconditions.checkCondition(StringUtils.isNotBlank(customer.getPaymentPassword()),
                i18nMessageService.get("system.customer.paymentPassword.unset"));
        PasswordVerifyResult result = paymentPasswordService.verifyPaymentPassword(
                customer.getId(), paymentPassword);
        Preconditions.checkCondition(result != PasswordVerifyResult.LOCKED,
                i18nMessageService.get("system.customer.paymentPassword.locked"));
        Preconditions.checkArgument(result == PasswordVerifyResult.CORRECT,
                i18nMessageService.get("system.customer.paymentPassword.current.incorrect"));
    }

    private WithdrawalVo toVo(WithdrawalBo withdrawal) {
        WithdrawalVo result = new WithdrawalVo();
        result.setId(withdrawal.getId());
        result.setPaymentBankId(withdrawal.getPaymentBankId());
        result.setAccountHolder(withdrawal.getAccountHolder());
        result.setAccountNumber(withdrawal.getAccountNumber());
        result.setRecipientDialCode(withdrawal.getRecipientDialCode());
        result.setRecipientPhone(withdrawal.getRecipientPhone());
        result.setBankName(withdrawal.getBankName());
        result.setAmount(withdrawal.getAmount());
        result.setFee(withdrawal.getFee());
        result.setNetAmount(withdrawal.getNetAmount());
        result.setStatus(withdrawal.getStatus());
        result.setCreateTime(withdrawal.getCreateTime());
        result.setReviewTime(withdrawal.getReviewTime());
        result.setPaidTime(withdrawal.getPaidTime());
        result.setRejectionReason(withdrawal.getRejectionReason());
        return result;
    }
}
