package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSubmissionWindow;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.withdrawal.WithdrawalAmountRules;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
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
    private final CustomerLedgerService customerLedgerService;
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
            CustomerLedgerService customerLedgerService,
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
        this.customerLedgerService = customerLedgerService;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional
    public WithdrawalVo submit(WithdrawalSubmitDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.request.required"));
        CustomerBo sessionCustomer = customerContextService.requireCurrentCustomer();
        CustomerBo customer = customerService.getCustomer(sessionCustomer.getId(), true);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        WithdrawalAccountBo account = withdrawalAccountService.getByCustomerId(customer.getId());
        Preconditions.checkCondition(account != null,
                i18nMessageService.get("system.withdrawal.account.unavailable"));
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        PaymentBankBo bank = paymentBankService.getEnabled(account.getPaymentBankId());
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.unavailable"));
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
        BigDecimal fee = WithdrawalAmountRules.calculateFee(
                amount, configuration.getFeeRate());
        BigDecimal netAmount = amount.subtract(fee);
        Preconditions.checkArgument(netAmount.signum() > 0,
                i18nMessageService.get("system.withdrawal.netAmount.invalid"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkCondition(before != null && before.compareTo(amount) >= 0,
                i18nMessageService.get("system.withdrawal.balance.insufficient"));
        Preconditions.checkError(customerService.decreaseBalance(customer.getId(), amount),
                i18nMessageService.get("system.withdrawal.hold.failed"));

        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setCreateTime(clock.instant());
        withdrawal.setCustomerId(customer.getId());
        withdrawal.setPaymentBankId(bank.getId());
        withdrawal.setAccountHolder(account.getAccountHolder());
        withdrawal.setAccountNumber(account.getAccountNumber());
        withdrawal.setBankName(bank.getName());
        withdrawal.setAmount(amount);
        withdrawal.setFee(fee);
        withdrawal.setNetAmount(netAmount);
        withdrawal.setStatus(WithdrawalStatus.PENDING);
        Preconditions.checkError(withdrawalRecordService.save(withdrawal),
                i18nMessageService.get("system.withdrawal.create.failed"));

        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customer.getId());
        entry.setAmount(amount);
        entry.setDirection(LedgerDirection.EXPENSE);
        entry.setType(LedgerType.WITHDRAWAL_HOLD);
        entry.setRef(withdrawal.getId().toString());
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(before.subtract(amount));
        Preconditions.checkError(customerLedgerService.append(entry),
                i18nMessageService.get("system.withdrawal.ledger.append.failed"));
        return toVo(withdrawal);
    }

    public WithdrawalConfigVo getConfig() {
        WithdrawalSettings configuration = settingService.getWithdrawalSettings();
        WithdrawalConfigVo result = new WithdrawalConfigVo();
        result.setFeeRate(configuration.getFeeRate().setScale(2).toPlainString());
        result.setMinAmount(WithdrawalAmountRules.formatWholeUnits(
                configuration.getMinAmount()));
        result.setMaxAmount(WithdrawalAmountRules.formatWholeUnits(
                configuration.getMaxAmount()));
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

    private boolean isWithinRange(String amount, WithdrawalSettings configuration) {
        BigDecimal value = new BigDecimal(amount);
        return value.compareTo(configuration.getMinAmount()) >= 0
                && value.compareTo(configuration.getMaxAmount()) <= 0;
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
        result.setBankName(withdrawal.getBankName());
        result.setAmount(WithdrawalAmountRules.formatWholeUnits(
                withdrawal.getAmount()));
        result.setFee(WithdrawalAmountRules.formatWholeUnits(
                withdrawal.getFee()));
        result.setNetAmount(WithdrawalAmountRules.formatWholeUnits(
                withdrawal.getNetAmount()));
        result.setStatus(withdrawal.getStatus());
        result.setCreateTime(withdrawal.getCreateTime());
        result.setReviewTime(withdrawal.getReviewTime());
        result.setPaidTime(withdrawal.getPaidTime());
        result.setRejectionReason(withdrawal.getRejectionReason());
        return result;
    }
}
