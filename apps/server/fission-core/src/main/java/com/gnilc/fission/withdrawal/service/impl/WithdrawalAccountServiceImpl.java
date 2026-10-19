package com.gnilc.fission.withdrawal.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.PhoneNumberRules;
import com.gnilc.fission.withdrawal.dao.WithdrawalAccountDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.dto.CustomerWithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAccountService;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 唯一 Withdrawal Account 的 Customer 与 Admin 管理实现。 */
@Service
public class WithdrawalAccountServiceImpl
        extends ServiceImpl<WithdrawalAccountDao, WithdrawalAccountBo>
        implements WithdrawalAccountService {
    private final PaymentBankService paymentBankService;
    private final CustomerContextService customerContextService;
    private final CustomerPaymentPasswordService paymentPasswordService;
    private final I18nMessageService i18nMessageService;

    public WithdrawalAccountServiceImpl(
            PaymentBankService paymentBankService,
            CustomerContextService customerContextService,
            CustomerPaymentPasswordService paymentPasswordService,
            I18nMessageService i18nMessageService) {
        this.paymentBankService = paymentBankService;
        this.customerContextService = customerContextService;
        this.paymentPasswordService = paymentPasswordService;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public WithdrawalAccountVo getCurrent() {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        return toVo(getByCustomerId(customer.getId()));
    }

    @Override
    @Transactional
    public void bindCurrent(WithdrawalAccountDto dto) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.account.required"));
        Preconditions.checkCondition(getByCustomerId(customer.getId()) == null,
                i18nMessageService.get("system.withdrawal.account.alreadyBound"));
        AccountValues values = validate(
                dto.getPaymentBankId(), dto.getAccountHolder(), dto.getAccountNumber(),
                dto.getDialCode(), dto.getPhone());
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        bindAccount(customer.getId(), values);
    }

    @Override
    public WithdrawalAccountVo getForCustomer(Long customerId) {
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        return toVo(getByCustomerId(customer.getId()));
    }

    @Override
    @Transactional
    public WithdrawalAccountVo saveForCustomer(CustomerWithdrawalAccountDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.account.required"));
        CustomerBo customer = customerContextService.requireCustomer(dto.getCustomerId());
        AccountValues values = validate(
                dto.getPaymentBankId(), dto.getAccountHolder(), dto.getAccountNumber(),
                dto.getDialCode(), dto.getPhone());
        return toVo(saveAccount(customer.getId(), values));
    }

    @Override
    public WithdrawalAccountBo getByCustomerId(Long customerId) {
        return lambdaQuery()
                .eq(WithdrawalAccountBo::getCustomerId, customerId)
                .one();
    }

    private WithdrawalAccountBo saveAccount(Long customerId, AccountValues values) {
        WithdrawalAccountBo account = getByCustomerId(customerId);
        if (account != null) {
            update(account, values);
            return account;
        }

        WithdrawalAccountBo created = new WithdrawalAccountBo();
        created.setCustomerId(customerId);
        apply(created, values);
        try {
            Preconditions.checkError(save(created),
                    i18nMessageService.get("system.withdrawal.account.save.failed"));
            return created;
        } catch (DuplicateKeyException exception) {
            WithdrawalAccountBo concurrent = getByCustomerId(customerId);
            if (concurrent == null) {
                throw duplicateIdentity(exception);
            }
            update(concurrent, values);
            return concurrent;
        }
    }

    private void bindAccount(Long customerId, AccountValues values) {
        WithdrawalAccountBo account = new WithdrawalAccountBo();
        account.setCustomerId(customerId);
        apply(account, values);
        try {
            Preconditions.checkError(save(account),
                    i18nMessageService.get("system.withdrawal.account.save.failed"));
        } catch (DuplicateKeyException exception) {
            if (getByCustomerId(customerId) != null) {
                throw new IllegalConditionException(
                        i18nMessageService.get("system.withdrawal.account.alreadyBound"),
                        exception);
            }
            throw duplicateIdentity(exception);
        }
    }

    private void update(WithdrawalAccountBo account, AccountValues values) {
        apply(account, values);
        try {
            Preconditions.checkError(updateById(account),
                    i18nMessageService.get("system.withdrawal.account.save.failed"));
        } catch (DuplicateKeyException exception) {
            throw duplicateIdentity(exception);
        }
    }

    private AccountValues validate(
            Long paymentBankId,
            String accountHolder,
            String accountNumber, String dialCode, String phone) {
        String validatedHolder = validateAccountHolder(accountHolder);
        String validatedNumber = validateAccountNumber(accountNumber);
        Preconditions.checkArgument(PhoneNumberRules.isValid(dialCode, phone),
                i18nMessageService.get("system.withdrawal.phone.invalid"));
        PaymentBankBo bank = paymentBankId == null
                ? null : paymentBankService.getById(paymentBankId);
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.binding.notFound"));
        Preconditions.checkCondition(Boolean.TRUE.equals(bank.getEnabled()),
                i18nMessageService.get("system.payment.bank.binding.disabled"));
        Preconditions.checkCondition(paymentBankService.hasEnabledTransferChannel(bank.getId()),
                i18nMessageService.get("system.payment.bank.binding.unsupported"));
        return new AccountValues(validatedHolder, validatedNumber, bank.getId(), dialCode, phone);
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

    private String validateAccountHolder(String value) {
        Preconditions.checkArgument(
                ClientBusinessStringRules.isCanonicalDisplayName(value, 100),
                i18nMessageService.get("system.withdrawal.account.accountHolder.invalid"));
        return value;
    }

    private String validateAccountNumber(String value) {
        Preconditions.checkArgument(value != null
                        && !value.isEmpty()
                        && value.codePointCount(0, value.length()) <= 64
                        && value.codePoints().allMatch(codePoint ->
                        codePoint >= 0x21
                                && codePoint <= 0x7E
                                && !(codePoint >= 'a' && codePoint <= 'z')),
                i18nMessageService.get("system.withdrawal.account.number.invalid"));
        return value;
    }

    private void apply(WithdrawalAccountBo account, AccountValues values) {
        account.setPaymentBankId(values.getPaymentBankId());
        account.setAccountHolder(values.getAccountHolder());
        account.setAccountNumber(values.getAccountNumber());
        account.setDialCode(values.getDialCode());
        account.setPhone(values.getPhone());
    }

    private InvalidArgumentException duplicateIdentity(DuplicateKeyException cause) {
        return new InvalidArgumentException(
                i18nMessageService.get("system.withdrawal.account.exists"), cause);
    }

    private WithdrawalAccountVo toVo(WithdrawalAccountBo account) {
        if (account == null) {
            return null;
        }
        PaymentBankBo bank = paymentBankService.getById(account.getPaymentBankId());
        WithdrawalAccountVo result = new WithdrawalAccountVo();
        result.setId(account.getId());
        result.setPaymentBankId(account.getPaymentBankId());
        result.setAccountHolder(account.getAccountHolder());
        result.setAccountNumber(account.getAccountNumber());
        result.setDialCode(account.getDialCode());
        result.setPhone(account.getPhone());
        if (bank != null) {
            result.setBankName(bank.getName());
        }
        String unavailableReason = null;
        if (bank == null) {
            unavailableReason = i18nMessageService.get("system.payment.bank.withdrawal.notFound");
        } else if (!Boolean.TRUE.equals(bank.getEnabled())) {
            unavailableReason = i18nMessageService.get("system.payment.bank.withdrawal.disabled");
        } else if (!paymentBankService.hasEnabledTransferChannel(bank.getId())) {
            unavailableReason = i18nMessageService.get("system.payment.bank.withdrawal.unsupported");
        }
        result.setAvailable(unavailableReason == null);
        result.setUnavailableReason(unavailableReason);
        return result;
    }

    @Value
    private static class AccountValues {
        String accountHolder;
        String accountNumber;
        Long paymentBankId;
        String dialCode;
        String phone;
    }
}
