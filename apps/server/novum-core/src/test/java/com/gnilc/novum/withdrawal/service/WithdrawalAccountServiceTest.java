package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.customer.service.CustomerPaymentPasswordService;
import com.gnilc.novum.withdrawal.dao.WithdrawalAccountDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.novum.withdrawal.service.impl.WithdrawalAccountServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalAccountServiceTest {
    private WithdrawalAccountDao dao;
    private WithdrawalBankService banks;
    private CustomerContextService customerContext;
    private CustomerPaymentPasswordService paymentPasswords;
    private WithdrawalAccountServiceImpl accounts;

    @BeforeEach
    void setUp() {
        dao = mock(WithdrawalAccountDao.class);
        banks = mock(WithdrawalBankService.class);
        customerContext = mock(CustomerContextService.class);
        paymentPasswords = mock(CustomerPaymentPasswordService.class);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        accounts = spy(new WithdrawalAccountServiceImpl(
                dao,
                banks,
                customerContext,
                paymentPasswords,
                new I18nMessageService(source, "en-US")));
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        customer.setPaymentPassword("bcrypt-hash");
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        WithdrawalBankBo bank = new WithdrawalBankBo();
        bank.setCode("044");
        bank.setStatus(true);
        when(banks.getEnabledByCode("044")).thenReturn(bank);
        when(paymentPasswords.verifyPaymentPassword(41L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        doReturn(0L).when(accounts).count(any());
        when(dao.insert(any(WithdrawalAccountBo.class))).thenAnswer(invocation -> {
            WithdrawalAccountBo account = invocation.getArgument(0);
            account.setId(8L);
            return 1;
        });
    }

    @Test
    void createPersistsCanonicalIdentityAndUsesCustomerLevelPaymentPassword() {
        Long id = accounts.create(validDto());

        assertThat(id).isEqualTo(8L);
        verify(dao).insert(org.mockito.ArgumentMatchers.argThat(
                (WithdrawalAccountBo account) ->
                account.getCustomerId() == 41L
                        && account.getHolder().equals("Segun Kazeem")
                        && account.getAccountNumber().equals("AB1234")
                        && account.getBankCode().equals("044")));
    }

    @Test
    void createRejectsNonCanonicalIdentityInsteadOfRewritingIt() {
        WithdrawalAccountDto dto = validDto();
        dto.setHolder(" Segun  Kazeem ");
        dto.setAccountNumber("ab 12 34");

        assertThatThrownBy(() -> accounts.create(dto))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void createRejectsNonAsciiAndControlCharactersInAccountNumber() {
        for (String accountNumber : new String[]{"ABÉ1234", "账户1234", "AB\u00001234"}) {
            WithdrawalAccountDto dto = validDto();
            dto.setAccountNumber(accountNumber);

            assertThatThrownBy(() -> accounts.create(dto))
                    .as("account number %s", accountNumber)
                    .isInstanceOf(InvalidArgumentException.class);
        }
    }

    @Test
    void createRejectsDuplicateIdentityBeforePasswordVerificationAndInsert() {
        doReturn(1L).when(accounts).count(any());

        assertThatThrownBy(() -> accounts.create(validDto()))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Withdrawal Account already exists.");

        verify(paymentPasswords, never()).verifyPaymentPassword(anyLong(), anyString());
        verify(dao, never()).insert(any(WithdrawalAccountBo.class));
    }

    @Test
    void updateRejectsAnotherAccountWithTheSameIdentityBeforePersistence() {
        WithdrawalAccountBo current = new WithdrawalAccountBo();
        current.setId(8L);
        current.setCustomerId(41L);
        when(dao.selectOne(any())).thenReturn(current);
        doReturn(1L).when(accounts).count(any());

        assertThatThrownBy(() -> accounts.update(8L, validDto()))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Withdrawal Account already exists.");

        verify(paymentPasswords, never()).verifyPaymentPassword(anyLong(), anyString());
        verify(dao, never()).updateById(any(WithdrawalAccountBo.class));
    }

    @Test
    void createMapsConcurrentUniqueKeyCollisionToTheDuplicateValidationError() {
        when(dao.insert(any(WithdrawalAccountBo.class)))
                .thenThrow(new DuplicateKeyException("duplicate identity"));

        assertThatThrownBy(() -> accounts.create(validDto()))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Withdrawal Account already exists.")
                .hasCauseInstanceOf(DuplicateKeyException.class);
    }

    private WithdrawalAccountDto validDto() {
        WithdrawalAccountDto dto = new WithdrawalAccountDto();
        dto.setBankCode("044");
        dto.setHolder("Segun Kazeem");
        dto.setAccountNumber("AB1234");
        dto.setPaymentPassword("123456");
        return dto;
    }
}
