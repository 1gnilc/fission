package com.gnilc.novum.deposit.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.referral.service.ReferralSettlementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositCompletionServiceTest {
    private final DepositRecordService deposits = mock(DepositRecordService.class);
    private final PaymentTransactionService transactions = mock(PaymentTransactionService.class);
    private final CustomerService customers = mock(CustomerService.class);
    private final CustomerLedgerService ledger = mock(CustomerLedgerService.class);
    private final PaymentCallbackLogService callbackLogs = mock(PaymentCallbackLogService.class);
    private final ReferralSettlementService referralSettlement =
            mock(ReferralSettlementService.class);
    private DepositCompletionService completion;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        completion = new DepositCompletionService(
                deposits,
                transactions,
                customers,
                ledger,
                callbackLogs,
                referralSettlement,
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void firstCompletionCreditsPrincipalAndGiftOnceAsSeparateLedgerEntries() {
        DepositBo deposit = pendingDeposit();
        PaymentTransactionBo transaction = inProgressTransaction();
        CustomerBo customer = customer();
        when(transactions.getByTxnId(transaction.getTxnId(), true)).thenReturn(transaction);
        when(deposits.getByTxnId(transaction.getTxnId(), true)).thenReturn(deposit);
        when(customers.getCustomer(41L, true)).thenReturn(customer);
        when(customers.completeDepositBalance(
                41L, new BigDecimal("3200.00"), new BigDecimal("3000.00")))
                .thenReturn(true);
        when(transactions.updateById(transaction)).thenReturn(true);
        when(deposits.updateById(deposit)).thenReturn(true);
        when(ledger.append(any(CustomerLedgerBo.class))).thenReturn(true);
        when(callbackLogs.append(any())).thenReturn(true);

        PaymentCallbackLogBo callbackLog = callbackLog();

        DepositCompletionResult result = completion.complete(
                new DepositCompletionCommand(
                        transaction.getTxnId(),
                        new BigDecimal("3000.00000"),
                        DepositCompletionSource.PROVIDER,
                        null,
                        callbackLog));

        assertThat(result.duplicate()).isFalse();
        assertThat(result.credit()).isEqualByComparingTo("3200.00");
        assertThat(deposit.getStatus()).isEqualTo(DepositStatus.PAID);
        assertThat(transaction.getStatus()).isEqualTo(PaymentTransactionStatus.COMPLETED);
        assertThat(transaction.getCompletionTime())
                .isEqualTo(Instant.parse("2026-08-14T05:00:00Z"));
        verify(ledger).append(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.getType() == LedgerType.DEPOSIT
                        && entry.getAmount().compareTo(new BigDecimal("3000.00")) == 0
                        && entry.getBalanceBefore().compareTo(new BigDecimal("1000.00")) == 0
                        && entry.getBalanceAfter().compareTo(new BigDecimal("4000.00")) == 0));
        verify(ledger).append(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.getType() == LedgerType.DEPOSIT_GIFT
                        && entry.getAmount().compareTo(new BigDecimal("200.00")) == 0
                        && entry.getBalanceBefore().compareTo(new BigDecimal("4000.00")) == 0
                        && entry.getBalanceAfter().compareTo(new BigDecimal("4200.00")) == 0));
        verify(callbackLogs).append(org.mockito.ArgumentMatchers.argThat(log ->
                log == callbackLog
                        && log.getResult() == PaymentCallbackResult.COMPLETED
                        && log.getHttpStatus() == 200));
        verify(referralSettlement).settle(
                customer,
                new BigDecimal("3000.00"),
                transaction.getTxnId());
    }

    @Test
    void duplicateCompletionReturnsExistingOutcomeWithoutFinancialEffects() {
        DepositBo deposit = pendingDeposit();
        deposit.setStatus(DepositStatus.PAID);
        deposit.setPaidTime(Instant.parse("2026-08-14T04:00:00Z"));
        PaymentTransactionBo transaction = inProgressTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setCompletionTime(Instant.parse("2026-08-14T04:00:00Z"));
        transaction.setSource(DepositCompletionSource.ADMIN);
        when(transactions.getByTxnId(transaction.getTxnId(), true)).thenReturn(transaction);
        when(deposits.getByTxnId(transaction.getTxnId(), true)).thenReturn(deposit);
        when(callbackLogs.appendIndependent(any())).thenReturn(true);

        PaymentCallbackLogBo callbackLog = callbackLog();

        DepositCompletionResult result = completion.complete(
                new DepositCompletionCommand(
                        transaction.getTxnId(),
                        new BigDecimal("3000.00"),
                        DepositCompletionSource.PROVIDER,
                        null,
                        callbackLog));

        assertThat(result.duplicate()).isTrue();
        assertThat(result.source()).isEqualTo(DepositCompletionSource.ADMIN);
        verify(customers, never()).completeDepositBalance(any(), any(), any());
        verify(ledger, never()).append(any());
        verify(referralSettlement, never()).settle(any(), any(), any());
        verify(callbackLogs).appendIndependent(org.mockito.ArgumentMatchers.argThat(log ->
                log == callbackLog
                        && log.getResult() == PaymentCallbackResult.DUPLICATE
                        && "DUPLICATE".equals(log.getMessage())));
    }

    @Test
    void amountMismatchFailsBeforeBalanceOrStateChanges() {
        when(transactions.getByTxnId("PT20260814010203004000000", true))
                .thenReturn(inProgressTransaction());
        when(deposits.getByTxnId("PT20260814010203004000000", true))
                .thenReturn(pendingDeposit());

        assertThatThrownBy(() -> completion.complete(new DepositCompletionCommand(
                "PT20260814010203004000000",
                new BigDecimal("2999.99"),
                DepositCompletionSource.PROVIDER,
                null)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Provider amount does not match Deposit Principal.");

        verify(customers, never()).completeDepositBalance(any(), any(), any());
    }

    @Test
    void adminReasonRejectsBoundaryWhitespaceInsteadOfTrimmingIt() {
        assertThatThrownBy(() -> completion.complete(new DepositCompletionCommand(
                "PT20260814010203004000000",
                new BigDecimal("3000.00"),
                DepositCompletionSource.ADMIN,
                " Bank confirmation ")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Admin completion reason must contain 1 to 500 characters.");

        verify(transactions, never()).getByTxnId(any(), anyBoolean());
    }

    private DepositBo pendingDeposit() {
        DepositBo deposit = new DepositBo();
        deposit.setId(5L);
        deposit.setCustomerId(41L);
        deposit.setTxnId("PT20260814010203004000000");
        deposit.setPrincipal(new BigDecimal("3000.00"));
        deposit.setGift(new BigDecimal("200.00"));
        deposit.setCredit(new BigDecimal("3200.00"));
        deposit.setStatus(DepositStatus.PENDING);
        return deposit;
    }

    private PaymentTransactionBo inProgressTransaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(7L);
        transaction.setDepositId(5L);
        transaction.setTxnId("PT20260814010203004000000");
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        return transaction;
    }

    private CustomerBo customer() {
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        customer.setBalance(new BigDecimal("1000.00"));
        customer.setDepositTotal(BigDecimal.ZERO.setScale(2));
        return customer;
    }

    private PaymentCallbackLogBo callbackLog() {
        PaymentCallbackLogBo log = new PaymentCallbackLogBo();
        log.setPaymentTransactionId(7L);
        log.setTxnId("PT20260814010203004000000");
        log.setResult(PaymentCallbackResult.COMPLETED);
        log.setMessage("COMPLETED");
        log.setHttpStatus(200);
        return log;
    }
}
