package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.customer.service.CustomerPaymentPasswordService;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.setting.service.SettingService;
import com.gnilc.novum.setting.service.WithdrawalSettings;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAmountOptionVo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalServiceTest {
    @Test
    void configurationReturnsOnlyAmountOptionsInsideTheCurrentRange() {
        WithdrawalAmountOptionService options = mock(WithdrawalAmountOptionService.class);
        SettingService settings = mock(SettingService.class);
        WithdrawalService service = new WithdrawalService(
                mock(CustomerContextService.class),
                mock(CustomerService.class),
                mock(CustomerPaymentPasswordService.class),
                mock(WithdrawalAccountService.class),
                mock(WithdrawalBankService.class),
                options,
                settings,
                mock(WithdrawalRecordService.class),
                mock(CustomerLedgerService.class),
                Clock.systemUTC(),
                mock(I18nMessageService.class));
        when(settings.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                new BigDecimal("5.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("4000.00"),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0)));
        when(options.getList()).thenReturn(List.of(
                amountOption("500.00"),
                amountOption("1000.00"),
                amountOption("3000.00"),
                amountOption("5000.00")));

        var result = service.getConfig();

        assertThat(result.getAmounts()).containsExactly("1000.00", "3000.00");
    }

    @Test
    void submissionHoldsRequestedAmountAndAppendsOneLedgerEntry() {
        CustomerContextService context = mock(CustomerContextService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerPaymentPasswordService passwords = mock(CustomerPaymentPasswordService.class);
        WithdrawalAccountService accounts = mock(WithdrawalAccountService.class);
        WithdrawalBankService banks = mock(WithdrawalBankService.class);
        WithdrawalAmountOptionService options = mock(WithdrawalAmountOptionService.class);
        SettingService settings = mock(SettingService.class);
        WithdrawalRecordService records = mock(WithdrawalRecordService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        WithdrawalService service = new WithdrawalService(
                context, customers, passwords, accounts, banks, options,
                settings, records, ledger,
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC),
                mock(I18nMessageService.class));
        CustomerBo sessionCustomer = new CustomerBo();
        sessionCustomer.setId(41L);
        when(context.requireCurrentCustomer()).thenReturn(sessionCustomer);
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        customer.setBalance(new BigDecimal("5000.00"));
        customer.setPaymentPassword("bcrypt-hash");
        when(customers.getCustomer(41L, true)).thenReturn(customer);
        WithdrawalAccountBo account = new WithdrawalAccountBo();
        account.setId(8L);
        account.setCustomerId(41L);
        account.setHolder("Segun Kazeem");
        account.setAccountNumber("AB1234");
        account.setBankCode("044");
        when(accounts.getOwned(8L, 41L)).thenReturn(account);
        WithdrawalBankBo bank = new WithdrawalBankBo();
        bank.setCode("044");
        bank.setName("Access Bank");
        bank.setStatus(true);
        when(banks.getEnabledByCode("044")).thenReturn(bank);
        when(passwords.verifyPaymentPassword(41L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
        option.setAmount(new BigDecimal("1000.00"));
        when(options.getByAmount(new BigDecimal("1000.00"))).thenReturn(option);
        when(settings.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                new BigDecimal("5.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("1000000.00"),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0)));
        when(customers.decreaseBalance(41L, new BigDecimal("1000.00"))).thenReturn(true);
        when(records.save(any(WithdrawalBo.class))).thenAnswer(invocation -> {
            WithdrawalBo withdrawal = invocation.getArgument(0);
            withdrawal.setId(17L);
            return true;
        });
        when(ledger.append(any())).thenReturn(true);
        WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
        dto.setAccountId(8L);
        dto.setAmount("1000.00");
        dto.setPaymentPassword("123456");

        var result = service.submit(dto);

        assertThat(result.getFee()).isEqualTo("50.00");
        assertThat(result.getNetAmount()).isEqualTo("950.00");
        verify(ledger).append(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.getType() == LedgerType.WITHDRAWAL_HOLD
                        && entry.getRef().equals("17")
                        && entry.getBalanceBefore().compareTo(new BigDecimal("5000.00")) == 0
                        && entry.getBalanceAfter().compareTo(new BigDecimal("4000.00")) == 0));
    }

    private WithdrawalAmountOptionVo amountOption(String amount) {
        WithdrawalAmountOptionVo option = new WithdrawalAmountOptionVo();
        option.setAmount(amount);
        return option;
    }
}
