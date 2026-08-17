package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.customer.service.CustomerPaymentPasswordService;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.payment.entity.bo.PaymentBankBo;
import com.gnilc.novum.payment.service.PaymentBankService;
import com.gnilc.novum.setting.service.SettingService;
import com.gnilc.novum.setting.service.WithdrawalSettings;
import com.gnilc.novum.withdrawal.WithdrawalAmountRules;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalVo;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalConfigVo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

/** Customer Withdrawal submission。 */
@Service
public class WithdrawalService {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final CustomerContextService context;
    private final CustomerService customers;
    private final CustomerPaymentPasswordService paymentPasswords;
    private final WithdrawalAccountService accounts;
    private final PaymentBankService banks;
    private final WithdrawalAmountOptionService options;
    private final SettingService settings;
    private final WithdrawalRecordService records;
    private final CustomerLedgerService ledger;
    private final Clock clock;
    private final I18nMessageService messages;

    public WithdrawalService(
            CustomerContextService context,
            CustomerService customers,
            CustomerPaymentPasswordService paymentPasswords,
            WithdrawalAccountService accounts,
            PaymentBankService banks,
            WithdrawalAmountOptionService options,
            SettingService settings,
            WithdrawalRecordService records,
            CustomerLedgerService ledger,
            Clock clock,
            I18nMessageService messages) {
        this.context = context;
        this.customers = customers;
        this.paymentPasswords = paymentPasswords;
        this.accounts = accounts;
        this.banks = banks;
        this.options = options;
        this.settings = settings;
        this.records = records;
        this.ledger = ledger;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional
    public WithdrawalVo submit(WithdrawalSubmitDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.withdrawal.request.required"));
        CustomerBo sessionCustomer = context.requireCurrentCustomer();
        CustomerBo customer = customers.getCustomer(sessionCustomer.getId(), true);
        Preconditions.checkCondition(customer != null,
                messages.get("system.customer.notFound"));
        WithdrawalAccountBo account = accounts.getOwned(dto.getAccountId(), customer.getId());
        Preconditions.checkCondition(account != null,
                messages.get("system.withdrawal.account.unavailable"));
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        PaymentBankBo bank = banks.getEnabled(account.getPaymentBankId());
        Preconditions.checkCondition(bank != null,
                messages.get("system.payment.bank.unavailable"));
        BigDecimal amount;
        try {
            amount = WithdrawalAmountRules.parse(dto.getAmount());
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.withdrawal.amount.invalid"), exception);
        }
        WithdrawalAmountOptionBo option = options.getByAmount(amount);
        Preconditions.checkArgument(option != null,
                messages.get("system.withdrawal.amount.unavailable"));
        WithdrawalSettings configuration = settings.getWithdrawalSettings();
        Preconditions.checkArgument(amount.compareTo(configuration.minAmount()) >= 0
                        && amount.compareTo(configuration.maxAmount()) <= 0,
                messages.get("system.withdrawal.amount.range.invalid"));
        BigDecimal fee = amount.multiply(configuration.feeRate())
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal netAmount = amount.subtract(fee);
        Preconditions.checkArgument(netAmount.signum() > 0,
                messages.get("system.withdrawal.netAmount.invalid"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkCondition(before != null && before.compareTo(amount) >= 0,
                messages.get("system.withdrawal.balance.insufficient"));
        Preconditions.checkError(customers.decreaseBalance(customer.getId(), amount),
                messages.get("system.withdrawal.hold.failed"));

        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setCreateTime(clock.instant());
        withdrawal.setCustomerId(customer.getId());
        withdrawal.setProvider(bank.getProvider());
        withdrawal.setProviderChannelCode(bank.getProviderChannelCode());
        withdrawal.setAccountHolder(account.getAccountHolder());
        withdrawal.setAccountNumber(account.getAccountNumber());
        withdrawal.setBankCode(bank.getBankCode());
        withdrawal.setBankName(bank.getName());
        withdrawal.setAmount(amount);
        withdrawal.setFee(fee);
        withdrawal.setNetAmount(netAmount);
        withdrawal.setStatus(WithdrawalStatus.PENDING);
        Preconditions.checkError(records.save(withdrawal),
                messages.get("system.withdrawal.create.failed"));

        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customer.getId());
        entry.setAmount(amount);
        entry.setDirection(LedgerDirection.EXPENSE);
        entry.setType(LedgerType.WITHDRAWAL_HOLD);
        entry.setRef(withdrawal.getId().toString());
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(before.subtract(amount));
        Preconditions.checkError(ledger.append(entry),
                messages.get("system.withdrawal.ledger.append.failed"));
        return toVo(withdrawal);
    }

    public WithdrawalConfigVo getConfig() {
        WithdrawalSettings configuration = settings.getWithdrawalSettings();
        WithdrawalConfigVo result = new WithdrawalConfigVo();
        result.setFeeRate(configuration.feeRate().setScale(2).toPlainString());
        result.setMinAmount(configuration.minAmount().setScale(2).toPlainString());
        result.setMaxAmount(configuration.maxAmount().setScale(2).toPlainString());
        result.setProcessingStart(configuration.processingStart().toString());
        result.setProcessingEnd(configuration.processingEnd().toString());
        result.setAmounts(options.getList().stream()
                .map(option -> option.getAmount())
                .filter(amount -> isWithinRange(amount, configuration))
                .toList());
        return result;
    }

    private boolean isWithinRange(String amount, WithdrawalSettings configuration) {
        BigDecimal value = new BigDecimal(amount);
        return value.compareTo(configuration.minAmount()) >= 0
                && value.compareTo(configuration.maxAmount()) <= 0;
    }

    public PageResult<WithdrawalVo> getPage(WithdrawalPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.withdrawal.query.required"));
        CustomerBo customer = context.requireCurrentCustomer();
        IPage<WithdrawalBo> page = records.lambdaQuery()
                .eq(WithdrawalBo::getCustomerId, customer.getId())
                .eq(dto.getStatus() != null, WithdrawalBo::getStatus, dto.getStatus())
                .orderByDesc(WithdrawalBo::getCreateTime)
                .orderByDesc(WithdrawalBo::getId)
                .page(dto.getPage());
        return PageResult.of(page, page.getRecords().stream().map(this::toVo).toList());
    }

    public WithdrawalVo getDetail(Long id) {
        CustomerBo customer = context.requireCurrentCustomer();
        WithdrawalBo withdrawal = records.lambdaQuery()
                .eq(WithdrawalBo::getId, id)
                .eq(WithdrawalBo::getCustomerId, customer.getId())
                .one();
        Preconditions.checkCondition(withdrawal != null,
                messages.get("system.withdrawal.notFound"));
        return toVo(withdrawal);
    }

    private void verifyPaymentPassword(CustomerBo customer, String paymentPassword) {
        Preconditions.checkCondition(StringUtils.isNotBlank(customer.getPaymentPassword()),
                messages.get("system.customer.paymentPassword.unset"));
        PasswordVerifyResult result = paymentPasswords.verifyPaymentPassword(
                customer.getId(), paymentPassword);
        Preconditions.checkCondition(result != PasswordVerifyResult.LOCKED,
                messages.get("system.customer.paymentPassword.locked"));
        Preconditions.checkArgument(result == PasswordVerifyResult.CORRECT,
                messages.get("system.customer.paymentPassword.current.incorrect"));
    }

    private WithdrawalVo toVo(WithdrawalBo withdrawal) {
        WithdrawalVo result = new WithdrawalVo();
        result.setId(withdrawal.getId());
        result.setProvider(withdrawal.getProvider());
        result.setProviderChannelCode(withdrawal.getProviderChannelCode());
        result.setAccountHolder(withdrawal.getAccountHolder());
        result.setAccountNumber(withdrawal.getAccountNumber());
        result.setBankCode(withdrawal.getBankCode());
        result.setBankName(withdrawal.getBankName());
        result.setAmount(withdrawal.getAmount().setScale(2).toPlainString());
        result.setFee(withdrawal.getFee().setScale(2).toPlainString());
        result.setNetAmount(withdrawal.getNetAmount().setScale(2).toPlainString());
        result.setStatus(withdrawal.getStatus());
        result.setCreateTime(withdrawal.getCreateTime());
        result.setReviewTime(withdrawal.getReviewTime());
        result.setPaidTime(withdrawal.getPaidTime());
        result.setRejectionReason(withdrawal.getRejectionReason());
        return result;
    }
}
