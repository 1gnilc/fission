package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.setting.service.WithdrawalSubmissionWindow;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WithdrawalServiceTest {
    private final CustomerContextService customerContextService =
            mock(CustomerContextService.class);
    private final WithdrawalRecordService withdrawalRecordService =
            mock(WithdrawalRecordService.class);
    private final CustomerService customerService = mock(CustomerService.class);
    private final CustomerPaymentPasswordService customerPaymentPasswordService =
            mock(CustomerPaymentPasswordService.class);
    private final WithdrawalAccountService withdrawalAccountService = mock(WithdrawalAccountService.class);
    private final PaymentBankService paymentBankService = mock(PaymentBankService.class);
    private final WithdrawalAmountOptionService withdrawalAmountOptionService =
            mock(WithdrawalAmountOptionService.class);
    private final SettingService settingService = mock(SettingService.class);
    private final CustomerBalanceMovementService customerBalanceMovementService =
            mock(CustomerBalanceMovementService.class);
    private final I18nMessageService i18nMessageService =
            mock(I18nMessageService.class);
    @SuppressWarnings("unchecked")
    private final LambdaQueryChainWrapper<WithdrawalBo> query =
            mock(LambdaQueryChainWrapper.class);
    private WithdrawalService withdrawalService;

    @BeforeEach
    void setUp() {
        withdrawalService = new WithdrawalService(
                customerContextService,
                customerService,
                customerPaymentPasswordService,
                withdrawalAccountService,
                paymentBankService,
                withdrawalAmountOptionService,
                settingService,
                withdrawalRecordService,
                customerBalanceMovementService,
                Clock.fixed(Instant.parse("2026-08-16T10:00:00Z"), ZoneId.of("UTC")),
                i18nMessageService);
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(withdrawalRecordService.lambdaQuery()).thenReturn(query);
        when(query.eq(any(), any())).thenReturn(query);
        when(query.in(anyBoolean(), any(), any(Collection.class))).thenReturn(query);
        when(query.orderByDesc(any(SFunction.class))).thenReturn(query);
        when(query.page(any(IPage.class))).thenReturn(new Page<>());
    }

    @Test
    void pageFiltersByEveryRequestedStatus() {
        Set<WithdrawalStatus> statuses = EnumSet.of(
                WithdrawalStatus.PENDING,
                WithdrawalStatus.APPROVED,
                WithdrawalStatus.TRANSFERRING);
        WithdrawalPageDto dto = new WithdrawalPageDto();
        dto.setStatuses(statuses);

        withdrawalService.getPage(dto);

        verify(query).in(eq(true), any(), eq(statuses));
    }

    @Test
    void pageDoesNotFilterWhenStatusCollectionIsEmpty() {
        WithdrawalPageDto dto = new WithdrawalPageDto();
        dto.setStatuses(Set.of());

        withdrawalService.getPage(dto);

        verify(query).in(eq(false), any(), eq(Set.of()));
    }

    @Test
    void pageRejectsMissingRequestBeforeResolvingCustomer() {
        when(i18nMessageService.get("system.withdrawal.query.required"))
                .thenReturn("Withdrawal query is required.");

        assertThatThrownBy(() -> withdrawalService.getPage(null))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Withdrawal query is required.");

        verifyNoInteractions(customerContextService, withdrawalRecordService);
    }

    @Test
    void submitRequiresAPreviousProductPurchaseBeforeResolvingWithdrawalDetails() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setEverPurchasedProduct(false);
        when(customerService.getCustomer(7L, true)).thenReturn(customer);
        when(i18nMessageService.get("system.withdrawal.eligibility.required"))
                .thenReturn("Please become a VIP before withdrawing.");
        WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
        dto.setAmount("1000.00");
        dto.setPaymentPassword("123456");

        assertThatThrownBy(() -> withdrawalService.submit(dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Please become a VIP before withdrawing.");

        verifyNoInteractions(
                withdrawalAccountService,
                customerPaymentPasswordService,
                paymentBankService,
                withdrawalAmountOptionService,
                settingService,
                withdrawalRecordService,
                customerBalanceMovementService);
    }

    @Test
    void submitRejectsAClosedWindowBeforeHoldingBalanceOrCreatingAWithdrawal() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setBalance(new BigDecimal("5000.00"));
        customer.setPaymentPassword("encoded");
        customer.setEverPurchasedProduct(true);
        when(customerService.getCustomer(7L, true)).thenReturn(customer);
        WithdrawalAccountBo account = new WithdrawalAccountBo();
        account.setCustomerId(7L);
        account.setPaymentBankId(44L);
        account.setAccountHolder("Amina Bello");
        account.setAccountNumber("AB1234");
        when(withdrawalAccountService.getByCustomerId(7L)).thenReturn(account);
        when(customerPaymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(com.gnilc.fission.customer.entity.enums.PasswordVerifyResult.CORRECT);
        com.gnilc.fission.payment.entity.bo.PaymentBankBo bank =
                new com.gnilc.fission.payment.entity.bo.PaymentBankBo();
        bank.setId(44L);
        bank.setName("Example Bank");
        when(paymentBankService.getEnabled(44L)).thenReturn(bank);
        WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
        option.setAmount(new BigDecimal("3000"));
        when(withdrawalAmountOptionService.getByAmount(new BigDecimal("3000"))).thenReturn(option);
        when(settingService.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                BigDecimal.ZERO.setScale(2),
                new BigDecimal("1000.00"),
                new BigDecimal("5000.00"),
                new WithdrawalSubmissionWindow(
                        true,
                        EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                        LocalTime.of(9, 0),
                        LocalTime.of(12, 0),
                        ZoneId.of("Africa/Lagos"))));
        when(i18nMessageService.get("system.withdrawal.submissionWindow.closed"))
                .thenReturn("Withdrawal applications are not accepted at this time.");
        WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
        dto.setAmount("3000.00");
        dto.setPaymentPassword("123456");

        assertThatThrownBy(() -> withdrawalService.submit(dto))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class)
                .hasMessage("Withdrawal applications are not accepted at this time.");

        verify(withdrawalRecordService, never()).save(any(WithdrawalBo.class));
        verifyNoInteractions(customerBalanceMovementService);
    }

    @Test
    void submitRoundsTheFeeBeforeCalculatingTheTransferAmount() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setBalance(new BigDecimal("50000.00"));
        customer.setPaymentPassword("encoded");
        customer.setEverPurchasedProduct(true);
        when(customerService.getCustomer(7L, true)).thenReturn(customer);
        WithdrawalAccountBo account = new WithdrawalAccountBo();
        account.setCustomerId(7L);
        account.setPaymentBankId(44L);
        account.setAccountHolder("Amina Bello");
        account.setAccountNumber("AB1234");
        when(withdrawalAccountService.getByCustomerId(7L)).thenReturn(account);
        when(customerPaymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(com.gnilc.fission.customer.entity.enums.PasswordVerifyResult.CORRECT);
        com.gnilc.fission.payment.entity.bo.PaymentBankBo bank =
                new com.gnilc.fission.payment.entity.bo.PaymentBankBo();
        bank.setId(44L);
        bank.setName("Example Bank");
        when(paymentBankService.getEnabled(44L)).thenReturn(bank);
        WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
        option.setAmount(new BigDecimal("30001"));
        when(withdrawalAmountOptionService.getByAmount(new BigDecimal("30001"))).thenReturn(option);
        when(settingService.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                new BigDecimal("1.00"),
                new BigDecimal("1000"),
                new BigDecimal("50000"),
                new WithdrawalSubmissionWindow(
                        false,
                        EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                        LocalTime.of(9, 0),
                        LocalTime.of(12, 0),
                        ZoneId.of("Africa/Lagos"))));
        when(withdrawalRecordService.save(any(WithdrawalBo.class)))
                .thenAnswer(invocation -> {
                    invocation.<WithdrawalBo>getArgument(0).setId(91L);
                    return true;
                });
        WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
        dto.setAmount("30001.00");
        dto.setPaymentPassword("123456");

        var result = withdrawalService.submit(dto);

        assertThat(result.getAmount()).isEqualByComparingTo("30001");
        assertThat(result.getPaymentBankId()).isEqualTo(44L);
        assertThat(result.getBankName()).isEqualTo("Example Bank");
        assertThat(result.getFee()).isEqualByComparingTo("300");
        assertThat(result.getNetAmount()).isEqualByComparingTo("29701");
        verify(withdrawalRecordService).save(
                org.mockito.ArgumentMatchers.argThat(withdrawal ->
                        new BigDecimal("300").equals(withdrawal.getFee())
                                && new BigDecimal("29701")
                                        .equals(withdrawal.getNetAmount())
                                && Long.valueOf(44L).equals(
                                withdrawal.getPaymentBankId())
                                && "Example Bank".equals(
                                withdrawal.getBankName())));
        verify(customerBalanceMovementService).apply(
                7L,
                LedgerType.WITHDRAWAL_HOLD,
                new BigDecimal("30001"),
                "91");
    }
}
