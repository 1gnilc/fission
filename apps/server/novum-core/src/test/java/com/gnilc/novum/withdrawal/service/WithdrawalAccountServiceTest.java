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
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalAccountServiceTest {
    @Test
    void createPersistsCanonicalIdentityAndUsesCustomerLevelPaymentPassword() {
        WithdrawalAccountDao dao = mock(WithdrawalAccountDao.class);
        WithdrawalBankService banks = mock(WithdrawalBankService.class);
        CustomerContextService customerContext = mock(CustomerContextService.class);
        CustomerPaymentPasswordService paymentPasswords =
                mock(CustomerPaymentPasswordService.class);
        WithdrawalAccountService service = new WithdrawalAccountServiceImpl(
                dao, banks, customerContext, paymentPasswords,
                mock(I18nMessageService.class));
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
        when(dao.insert(any(WithdrawalAccountBo.class))).thenAnswer(invocation -> {
            WithdrawalAccountBo account = invocation.getArgument(0);
            account.setId(8L);
            return 1;
        });
        WithdrawalAccountDto dto = new WithdrawalAccountDto();
        dto.setBankCode("044");
        dto.setHolder("Segun Kazeem");
        dto.setAccountNumber("AB1234");
        dto.setPaymentPassword("123456");

        Long id = service.create(dto);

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
        WithdrawalAccountDao dao = mock(WithdrawalAccountDao.class);
        WithdrawalBankService banks = mock(WithdrawalBankService.class);
        CustomerContextService customerContext = mock(CustomerContextService.class);
        CustomerPaymentPasswordService paymentPasswords =
                mock(CustomerPaymentPasswordService.class);
        WithdrawalAccountService service = new WithdrawalAccountServiceImpl(
                dao, banks, customerContext, paymentPasswords,
                mock(I18nMessageService.class));
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        WithdrawalAccountDto dto = new WithdrawalAccountDto();
        dto.setBankCode("044");
        dto.setHolder(" Segun  Kazeem ");
        dto.setAccountNumber("ab 12 34");

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void createRejectsNonAsciiAndControlCharactersInAccountNumber() {
        WithdrawalAccountDao dao = mock(WithdrawalAccountDao.class);
        WithdrawalBankService banks = mock(WithdrawalBankService.class);
        CustomerContextService customerContext = mock(CustomerContextService.class);
        CustomerPaymentPasswordService paymentPasswords =
                mock(CustomerPaymentPasswordService.class);
        WithdrawalAccountService service = new WithdrawalAccountServiceImpl(
                dao, banks, customerContext, paymentPasswords,
                mock(I18nMessageService.class));
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);

        for (String accountNumber : new String[]{"ABÉ1234", "账户1234", "AB\u00001234"}) {
            WithdrawalAccountDto dto = new WithdrawalAccountDto();
            dto.setBankCode("044");
            dto.setHolder("Segun Kazeem");
            dto.setAccountNumber(accountNumber);

            assertThatThrownBy(() -> service.create(dto))
                    .as("account number %s", accountNumber)
                    .isInstanceOf(InvalidArgumentException.class);
        }
    }
}
