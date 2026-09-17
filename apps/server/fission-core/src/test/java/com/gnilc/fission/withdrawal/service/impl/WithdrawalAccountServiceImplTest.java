package com.gnilc.fission.withdrawal.service.impl;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.dto.CustomerWithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAccountDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import com.gnilc.common.exception.InvalidArgumentException;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalAccountServiceImplTest {
    private final PaymentBankService banks = mock(PaymentBankService.class);
    private final CustomerContextService customerContext = mock(CustomerContextService.class);
    private final CustomerPaymentPasswordService paymentPasswords =
            mock(CustomerPaymentPasswordService.class);
    private LambdaQueryChainWrapper<WithdrawalAccountBo> accountQuery;
    private WithdrawalAccountServiceImpl accounts;

    @BeforeEach
    void setUp() {
        accounts = spy(new WithdrawalAccountServiceImpl(
                banks,
                customerContext,
                paymentPasswords,
                mock(I18nMessageService.class)));
        accountQuery = mock(LambdaQueryChainWrapper.class,
                org.mockito.Answers.RETURNS_SELF);
        doReturn(accountQuery).when(accountQuery).eq(
                any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class), any());
        doReturn(accountQuery).when(accounts).lambdaQuery();
    }

    @Test
    void customerBindCreatesTheOnlyAccountAfterPaymentPasswordVerification() {
        CustomerBo customer = customer(7L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        when(paymentPasswords.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        when(banks.getEnabled(44L)).thenReturn(bank(44L));
        when(accountQuery.one()).thenReturn(null);
        doAnswer(invocation -> {
            WithdrawalAccountBo account = invocation.getArgument(0);
            account.setId(9L);
            return true;
        }).when(accounts).save(any(WithdrawalAccountBo.class));

        accounts.bindCurrent(dto("123456"));

        ArgumentCaptor<WithdrawalAccountBo> saved = ArgumentCaptor.forClass(WithdrawalAccountBo.class);
        verify(accounts).save(saved.capture());
        assertThat(saved.getValue().getDialCode()).isEqualTo("234");
        assertThat(saved.getValue().getPhone()).isEqualTo("8012345678");
        verify(accounts, never()).updateById(any(WithdrawalAccountBo.class));
        verify(paymentPasswords).verifyPaymentPassword(7L, "123456");
    }

    @Test
    void customerCannotReplaceAnExistingAccount() {
        CustomerBo customer = customer(7L);
        WithdrawalAccountBo existing = new WithdrawalAccountBo();
        existing.setId(9L);
        existing.setCustomerId(7L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        when(paymentPasswords.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        when(banks.getEnabled(44L)).thenReturn(bank(44L));
        when(accountQuery.one()).thenReturn(existing);
        assertThatThrownBy(() -> accounts.bindCurrent(dto("123456")))
                .isInstanceOf(IllegalConditionException.class);

        verify(accounts, never()).save(any(WithdrawalAccountBo.class));
        verify(accounts, never()).updateById(any(WithdrawalAccountBo.class));
        verify(paymentPasswords, never()).verifyPaymentPassword(any(), any());
    }

    @Test
    void adminSaveUsesTheSameResourceWithoutCustomerPasswordVerification() {
        CustomerBo customer = customer(7L);
        when(customerContext.requireCustomer(7L)).thenReturn(customer);
        when(banks.getEnabled(44L)).thenReturn(bank(44L));
        when(banks.getById(44L)).thenReturn(bank(44L));
        when(accountQuery.one()).thenReturn(null);
        doAnswer(invocation -> {
            WithdrawalAccountBo account = invocation.getArgument(0);
            account.setId(9L);
            return true;
        }).when(accounts).save(any(WithdrawalAccountBo.class));
        CustomerWithdrawalAccountDto dto = new CustomerWithdrawalAccountDto();
        dto.setCustomerId(7L);
        dto.setPaymentBankId(44L);
        dto.setAccountHolder("Amina Bello");
        dto.setAccountNumber("AB1234");
        dto.setDialCode("234");
        dto.setPhone("8012345678");

        var result = accounts.saveForCustomer(dto);
        assertThat(result.getId()).isEqualTo(9L);
        assertThat(result.getDialCode()).isEqualTo("234");
        assertThat(result.getPhone()).isEqualTo("8012345678");

        verify(paymentPasswords, never()).verifyPaymentPassword(any(), any());
    }

    @ParameterizedTest
    @CsvSource(value = {
            "1,8012345678", "+234,8012345678", "234,801234567", "234,08012345678",
            "234,2348012345678", "234,801234567a", "234,８012345678", "NULL,8012345678", "234,NULL"
    }, nullValues = "NULL")
    void bothBindingAndAdminSaveRejectUnsupportedOrMalformedPhones(String dialCode, String phone) {
        when(customerContext.requireCurrentCustomer()).thenReturn(customer(7L));
        when(customerContext.requireCustomer(7L)).thenReturn(customer(7L));
        WithdrawalAccountDto binding = dto("123456");
        binding.setDialCode(dialCode);
        binding.setPhone(phone);
        CustomerWithdrawalAccountDto admin = new CustomerWithdrawalAccountDto();
        admin.setCustomerId(7L);
        admin.setPaymentBankId(binding.getPaymentBankId());
        admin.setAccountHolder(binding.getAccountHolder());
        admin.setAccountNumber(binding.getAccountNumber());
        admin.setDialCode(dialCode);
        admin.setPhone(phone);
        assertThatThrownBy(() -> accounts.bindCurrent(binding)).isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> accounts.saveForCustomer(admin)).isInstanceOf(InvalidArgumentException.class);
        verify(accounts, never()).save(any(WithdrawalAccountBo.class));
        verify(accounts, never()).updateById(any(WithdrawalAccountBo.class));
        verify(paymentPasswords, never()).verifyPaymentPassword(any(), any());
    }

    private WithdrawalAccountDto dto(String paymentPassword) {
        WithdrawalAccountDto dto = new WithdrawalAccountDto();
        dto.setPaymentBankId(44L);
        dto.setAccountHolder("Amina Bello");
        dto.setAccountNumber("AB1234");
        dto.setDialCode("234");
        dto.setPhone("8012345678");
        dto.setPaymentPassword(paymentPassword);
        return dto;
    }

    private CustomerBo customer(Long id) {
        CustomerBo customer = new CustomerBo();
        customer.setId(id);
        customer.setPaymentPassword("encoded");
        return customer;
    }

    private PaymentBankBo bank(Long id) {
        PaymentBankBo bank = new PaymentBankBo();
        bank.setId(id);
        bank.setName("Example Bank");
        bank.setEnabled(true);
        return bank;
    }
}
