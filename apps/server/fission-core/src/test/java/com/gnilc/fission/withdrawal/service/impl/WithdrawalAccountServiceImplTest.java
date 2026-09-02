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
    private final PaymentBankService paymentBankService = mock(PaymentBankService.class);
    private final CustomerContextService customerContext = mock(CustomerContextService.class);
    private final CustomerPaymentPasswordService customerPaymentPasswordService =
            mock(CustomerPaymentPasswordService.class);
    private LambdaQueryChainWrapper<WithdrawalAccountBo> accountQuery;
    private WithdrawalAccountServiceImpl withdrawalAccountService;

    @BeforeEach
    void setUp() {
        withdrawalAccountService = spy(new WithdrawalAccountServiceImpl(
                paymentBankService,
                customerContext,
                customerPaymentPasswordService,
                mock(I18nMessageService.class)));
        accountQuery = mock(LambdaQueryChainWrapper.class,
                org.mockito.Answers.RETURNS_SELF);
        doReturn(accountQuery).when(accountQuery).eq(
                any(com.baomidou.mybatisplus.core.toolkit.support.SFunction.class), any());
        doReturn(accountQuery).when(withdrawalAccountService).lambdaQuery();
    }

    @Test
    void customerBindCreatesTheOnlyAccountAfterPaymentPasswordVerification() {
        CustomerBo customer = customer(7L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        when(customerPaymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        when(paymentBankService.getEnabled(44L)).thenReturn(bank(44L));
        when(accountQuery.one()).thenReturn(null);
        doAnswer(invocation -> {
            WithdrawalAccountBo account = invocation.getArgument(0);
            account.setId(9L);
            return true;
        }).when(withdrawalAccountService).save(any(WithdrawalAccountBo.class));

        withdrawalAccountService.bindCurrent(dto("123456"));

        verify(withdrawalAccountService).save(any(WithdrawalAccountBo.class));
        verify(withdrawalAccountService, never()).updateById(any(WithdrawalAccountBo.class));
        verify(customerPaymentPasswordService).verifyPaymentPassword(7L, "123456");
    }

    @Test
    void customerCannotReplaceAnExistingAccount() {
        CustomerBo customer = customer(7L);
        WithdrawalAccountBo existing = new WithdrawalAccountBo();
        existing.setId(9L);
        existing.setCustomerId(7L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        when(customerPaymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        when(paymentBankService.getEnabled(44L)).thenReturn(bank(44L));
        when(accountQuery.one()).thenReturn(existing);
        assertThatThrownBy(() -> withdrawalAccountService.bindCurrent(dto("123456")))
                .isInstanceOf(IllegalConditionException.class);

        verify(withdrawalAccountService, never()).save(any(WithdrawalAccountBo.class));
        verify(withdrawalAccountService, never()).updateById(any(WithdrawalAccountBo.class));
        verify(customerPaymentPasswordService, never()).verifyPaymentPassword(any(), any());
    }

    @Test
    void adminSaveUsesTheSameResourceWithoutCustomerPasswordVerification() {
        CustomerBo customer = customer(7L);
        when(customerContext.requireCustomer(7L)).thenReturn(customer);
        when(paymentBankService.getEnabled(44L)).thenReturn(bank(44L));
        when(paymentBankService.getById(44L)).thenReturn(bank(44L));
        when(accountQuery.one()).thenReturn(null);
        doAnswer(invocation -> {
            WithdrawalAccountBo account = invocation.getArgument(0);
            account.setId(9L);
            return true;
        }).when(withdrawalAccountService).save(any(WithdrawalAccountBo.class));
        CustomerWithdrawalAccountDto dto = new CustomerWithdrawalAccountDto();
        dto.setCustomerId(7L);
        dto.setPaymentBankId(44L);
        dto.setAccountHolder("Amina Bello");
        dto.setAccountNumber("AB1234");

        assertThat(withdrawalAccountService.saveForCustomer(dto).getId()).isEqualTo(9L);

        verify(customerPaymentPasswordService, never()).verifyPaymentPassword(any(), any());
    }

    private WithdrawalAccountDto dto(String paymentPassword) {
        WithdrawalAccountDto dto = new WithdrawalAccountDto();
        dto.setPaymentBankId(44L);
        dto.setAccountHolder("Amina Bello");
        dto.setAccountNumber("AB1234");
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
