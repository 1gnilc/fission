package com.gnilc.novum.withdrawal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.customer.service.CustomerPaymentPasswordService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.withdrawal.dao.WithdrawalAccountDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import com.gnilc.novum.withdrawal.entity.dto.PaymentPasswordDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAccountService;
import com.gnilc.novum.withdrawal.service.WithdrawalBankService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Withdrawal Account 持久化管理实现。 */
@Service
public class WithdrawalAccountServiceImpl
        extends ServiceImpl<WithdrawalAccountDao, WithdrawalAccountBo>
        implements WithdrawalAccountService {
    private final WithdrawalAccountDao withdrawalAccountDao;
    private final WithdrawalBankService banks;
    private final CustomerContextService customerContext;
    private final CustomerPaymentPasswordService paymentPasswords;
    private final I18nMessageService messages;

    public WithdrawalAccountServiceImpl(
            WithdrawalAccountDao withdrawalAccountDao,
            WithdrawalBankService banks,
            CustomerContextService customerContext,
            CustomerPaymentPasswordService paymentPasswords,
            I18nMessageService messages) {
        this.withdrawalAccountDao = withdrawalAccountDao;
        this.banks = banks;
        this.customerContext = customerContext;
        this.paymentPasswords = paymentPasswords;
        this.messages = messages;
    }

    @Override
    @Transactional
    public Long create(WithdrawalAccountDto dto) {
        CustomerBo customer = customerContext.requireCurrentCustomer();
        AccountValues values = validate(dto, customer, null);
        WithdrawalAccountBo account = new WithdrawalAccountBo();
        account.setCustomerId(customer.getId());
        apply(account, values);
        try {
            Preconditions.checkError(withdrawalAccountDao.insert(account) == 1,
                    messages.get("system.withdrawal.account.save.failed"));
        } catch (DuplicateKeyException exception) {
            throw duplicateIdentity(exception);
        }
        return account.getId();
    }

    @Override
    @Transactional
    public void update(Long accountId, WithdrawalAccountDto dto) {
        CustomerBo customer = customerContext.requireCurrentCustomer();
        WithdrawalAccountBo account = requireOwned(accountId, customer.getId());
        AccountValues values = validate(dto, customer, account.getId());
        apply(account, values);
        try {
            Preconditions.checkError(withdrawalAccountDao.updateById(account) == 1,
                    messages.get("system.withdrawal.account.save.failed"));
        } catch (DuplicateKeyException exception) {
            throw duplicateIdentity(exception);
        }
    }

    @Override
    @Transactional
    public void remove(Long accountId, PaymentPasswordDto dto) {
        CustomerBo customer = customerContext.requireCurrentCustomer();
        WithdrawalAccountBo account = requireOwned(accountId, customer.getId());
        verifyPaymentPassword(customer, dto == null ? null : dto.getPaymentPassword());
        account.setAccountNumber(account.getAccountNumber() + "_del_" + account.getId());
        Preconditions.checkError(withdrawalAccountDao.updateById(account) == 1
                        && withdrawalAccountDao.deleteById(account.getId()) == 1,
                messages.get("system.withdrawal.account.remove.failed"));
    }

    @Override
    public List<WithdrawalAccountVo> getList() {
        CustomerBo customer = customerContext.requireCurrentCustomer();
        List<WithdrawalAccountBo> accounts = withdrawalAccountDao.selectList(
                new LambdaQueryWrapper<WithdrawalAccountBo>()
                        .eq(WithdrawalAccountBo::getCustomerId, customer.getId())
                        .orderByDesc(WithdrawalAccountBo::getCreateTime)
                        .orderByDesc(WithdrawalAccountBo::getId));
        Map<String, WithdrawalBankBo> bankByCode = banks.list().stream()
                .collect(Collectors.toMap(WithdrawalBankBo::getCode, Function.identity()));
        return accounts.stream().map(account -> toVo(account,
                bankByCode.get(account.getBankCode()))).toList();
    }

    @Override
    public WithdrawalAccountBo getOwned(Long accountId, Long customerId) {
        return withdrawalAccountDao.selectOne(new LambdaQueryWrapper<WithdrawalAccountBo>()
                .eq(WithdrawalAccountBo::getId, accountId)
                .eq(WithdrawalAccountBo::getCustomerId, customerId));
    }

    private AccountValues validate(
            WithdrawalAccountDto dto,
            CustomerBo customer,
            Long excludedAccountId) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.withdrawal.account.required"));
        String holder = validateHolder(dto.getHolder());
        String accountNumber = validateAccountNumber(dto.getAccountNumber());
        WithdrawalBankBo bank = banks.getEnabledByCode(dto.getBankCode());
        Preconditions.checkCondition(bank != null,
                messages.get("system.withdrawal.bank.unavailable"));
        ensureUnique(bank.getCode(), accountNumber, excludedAccountId);
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        return new AccountValues(holder, accountNumber, bank.getCode());
    }

    private void ensureUnique(String bankCode, String accountNumber, Long excludedAccountId) {
        long count = count(new LambdaQueryWrapper<WithdrawalAccountBo>()
                .eq(WithdrawalAccountBo::getBankCode, bankCode)
                .eq(WithdrawalAccountBo::getAccountNumber, accountNumber)
                .ne(excludedAccountId != null,
                        WithdrawalAccountBo::getId,
                        excludedAccountId));
        Preconditions.checkArgument(count == 0,
                messages.get("system.withdrawal.account.exists"));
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

    private String validateHolder(String value) {
        Preconditions.checkArgument(
                ClientBusinessStringRules.isCanonicalDisplayName(value, 100),
                messages.get("system.withdrawal.account.holder.invalid"));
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
                messages.get("system.withdrawal.account.number.invalid"));
        return value;
    }

    private WithdrawalAccountBo requireOwned(Long accountId, Long customerId) {
        WithdrawalAccountBo account = getOwned(accountId, customerId);
        Preconditions.checkCondition(account != null,
                messages.get("system.withdrawal.account.notFound"));
        return account;
    }

    private void apply(WithdrawalAccountBo account, AccountValues values) {
        account.setHolder(values.holder());
        account.setAccountNumber(values.accountNumber());
        account.setBankCode(values.bankCode());
    }

    private InvalidArgumentException duplicateIdentity(DuplicateKeyException cause) {
        return new InvalidArgumentException(
                messages.get("system.withdrawal.account.exists"), cause);
    }

    private WithdrawalAccountVo toVo(WithdrawalAccountBo account, WithdrawalBankBo bank) {
        WithdrawalAccountVo result = new WithdrawalAccountVo();
        result.setId(account.getId());
        result.setHolder(account.getHolder());
        result.setAccountNumber(account.getAccountNumber());
        result.setBankCode(account.getBankCode());
        result.setBankName(bank == null ? account.getBankCode() : bank.getName());
        result.setAvailable(bank != null && Boolean.TRUE.equals(bank.getStatus()));
        return result;
    }

    private record AccountValues(String holder, String accountNumber, String bankCode) {
    }
}
