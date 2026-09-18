package com.gnilc.fission.withdrawal.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.StringRules;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.service.PaymentBankService;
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

/** 维护客户唯一保存的提现账户，区分客户首次绑定与管理员替换，不改写已有提现收款快照。 */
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

    /** 客户仅能首次绑定自己的账户，并通过支付密码验证；重复绑定与银行账号身份冲突分别报告。 */
    @Override
    @Transactional
    public void bindCurrent(WithdrawalAccountDto dto) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.account.required"));
        Preconditions.checkCondition(getByCustomerId(customer.getId()) == null,
                i18nMessageService.get("system.withdrawal.account.alreadyBound"));
        AccountValues values = validate(
                dto.getPaymentBankId(), dto.getAccountHolder(), dto.getAccountNumber());
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        bindAccount(customer.getId(), values);
    }

    @Override
    public WithdrawalAccountVo getForCustomer(Long customerId) {
        CustomerBo customer = customerContextService.requireCustomer(customerId);
        return toVo(getByCustomerId(customer.getId()));
    }

    /** 管理员为指定客户创建或替换保存账户，不要求客户支付密码；不连带改变已有提现申请。 */
    @Override
    @Transactional
    public WithdrawalAccountVo saveForCustomer(CustomerWithdrawalAccountDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.account.required"));
        CustomerBo customer = customerContextService.requireCustomer(dto.getCustomerId());
        AccountValues values = validate(
                dto.getPaymentBankId(), dto.getAccountHolder(), dto.getAccountNumber());
        return toVo(saveAccount(customer.getId(), values));
    }

    @Override
    public WithdrawalAccountBo getByCustomerId(Long customerId) {
        return lambdaQuery()
                .eq(WithdrawalAccountBo::getCustomerId, customerId)
                .one();
    }

    /**
     * 按客户唯一身份创建或更新账户。
     * <p>并发创建失败后，只有确认为同一客户已有账户才继续更新；其他银行账号唯一性冲突仍作为失败报告。</p>
     */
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
            String accountNumber) {
        String validatedHolder = validateAccountHolder(accountHolder);
        String validatedNumber = validateAccountNumber(accountNumber);
        PaymentBankBo bank = paymentBankService.getEnabled(paymentBankId);
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.unavailable"));
        return new AccountValues(validatedHolder, validatedNumber, bank.getId());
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
                StringRules.isSingleSpacedText(value, 100),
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
        if (bank != null) {
            result.setBankName(bank.getName());
        }
        result.setAvailable(bank != null && Boolean.TRUE.equals(bank.getEnabled()));
        return result;
    }

    /** 已通过户名、账号及银行可用性校验的账户值。 */
    @Value
    private static class AccountValues {
        /** 收款账户户名，校验通过后按原值保存。 */
        String accountHolder;
        /** 完整收款账号；与支付银行 ID 共同构成唯一账户身份。 */
        String accountNumber;
        /** 关联的支付银行 ID。 */
        Long paymentBankId;
    }
}
