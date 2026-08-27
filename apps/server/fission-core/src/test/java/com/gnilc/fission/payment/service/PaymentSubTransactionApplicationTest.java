package com.gnilc.fission.payment.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.service.DepositRecordService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.referral.service.ReferralSettlementService;
import com.gnilc.fission.withdrawal.service.WithdrawalCompletionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentSubTransactionApplicationTest {
    private static final String TRANSACTION_NO =
            "PT20260826010203000000000";
    private static final Instant APPLIED_AT =
            Instant.parse("2026-08-26T01:02:03Z");

    @Test
    void initialCollectionCreditsTheActualAmountAndCompletesTheParent() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalCompletionService withdrawals =
                mock(WithdrawalCompletionService.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        PaymentSubTransactionApplication application =
                new PaymentSubTransactionApplication(
                        subTransactions,
                        transactions,
                        deposits,
                        customers,
                        ledger,
                        referrals,
                        withdrawals,
                        Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                        messages);

        PaymentTransactionBo transaction = collectionTransaction();
        DepositBo deposit = deposit("100.000000", "5.000000", "0.000000");
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        customer.setBalance(new BigDecimal("10.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(null);
        when(deposits.getById(20L, true)).thenReturn(deposit);
        when(customers.getCustomer(30L, true)).thenReturn(customer);
        when(subTransactions.insert(any())).thenReturn(true);
        when(customers.applyDepositPayment(
                30L,
                new BigDecimal("40.000000"),
                new BigDecimal("40.000000"))).thenReturn(true);
        when(ledger.append(any())).thenReturn(true);
        when(transactions.updateById(transaction)).thenReturn(true);
        when(deposits.updateById(deposit)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                new VerifiedPaymentSubTransaction(
                        PaymentOperation.COLLECTION,
                        TRANSACTION_NO,
                        PaymentSubTransactionType.INITIAL,
                        PaymentSubTransactionOutcome.SUCCEEDED,
                        "PROVIDER-ORDER-1",
                        "PROVIDER-ORDER-1",
                        new BigDecimal("40.0000"),
                        PaymentCompletionSource.PROVIDER,
                        null,
                        null));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("40.000000");
        assertThat(deposit.getStatus()).isEqualTo(DepositStatus.PAID);
        assertThat(deposit.getPaidTime()).isEqualTo(APPLIED_AT);
        assertThat(transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.COMPLETED);
        ArgumentCaptor<CustomerLedgerBo> entry =
                ArgumentCaptor.forClass(CustomerLedgerBo.class);
        verify(ledger).append(entry.capture());
        assertThat(entry.getValue().getType()).isEqualTo(LedgerType.DEPOSIT);
        assertThat(entry.getValue().getRef()).isEqualTo("20");
        assertThat(entry.getValue().getAmount())
                .isEqualByComparingTo("40.000000");
        verify(referrals).settle(
                customer, new BigDecimal("40.000000"), "20");
    }

    @Test
    void repeatCollectionCrossesTheTargetAndAwardsGiftOnce() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalCompletionService withdrawals =
                mock(WithdrawalCompletionService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                customers,
                ledger,
                referrals,
                withdrawals);

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        DepositBo deposit = deposit("100.000000", "5.000000", "40.000000");
        deposit.setStatus(DepositStatus.PAID);
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        customer.setBalance(new BigDecimal("50.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(null);
        when(deposits.getById(20L, true)).thenReturn(deposit);
        when(customers.getCustomer(30L, true)).thenReturn(customer);
        when(subTransactions.insert(any())).thenReturn(true);
        when(customers.applyDepositPayment(
                30L,
                new BigDecimal("65.000000"),
                new BigDecimal("60.000000"))).thenReturn(true);
        when(ledger.append(any())).thenReturn(true);
        when(deposits.updateById(deposit)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "60.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("100.000000");
        ArgumentCaptor<CustomerLedgerBo> entries =
                ArgumentCaptor.forClass(CustomerLedgerBo.class);
        verify(ledger, org.mockito.Mockito.times(2)).append(entries.capture());
        assertThat(entries.getAllValues())
                .extracting(CustomerLedgerBo::getType)
                .containsExactly(LedgerType.DEPOSIT, LedgerType.DEPOSIT_GIFT);
        assertThat(entries.getAllValues())
                .extracting(CustomerLedgerBo::getRef)
                .containsOnly("20");
        verify(transactions, never()).updateById(transaction);
    }

    @Test
    void repeatCollectionBeforeInitialPersistsTheProviderOrderWithoutCompletingParent() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalCompletionService withdrawals =
                mock(WithdrawalCompletionService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                customers,
                ledger,
                referrals,
                withdrawals);

        PaymentTransactionBo transaction = collectionTransaction();
        DepositBo deposit = deposit("100.000000", "5.000000", "0.000000");
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        customer.setBalance(new BigDecimal("10.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(null);
        when(deposits.getById(20L, true)).thenReturn(deposit);
        when(customers.getCustomer(30L, true)).thenReturn(customer);
        when(subTransactions.insert(any())).thenReturn(true);
        when(customers.applyDepositPayment(
                30L,
                new BigDecimal("40.000000"),
                new BigDecimal("40.000000"))).thenReturn(true);
        when(ledger.append(any())).thenReturn(true);
        when(transactions.updateById(transaction)).thenReturn(true);
        when(deposits.updateById(deposit)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "40.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(transaction.getProviderTransactionNo())
                .isEqualTo("PROVIDER-ORDER-1");
        assertThat(transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.IN_PROGRESS);
        assertThat(deposit.getStatus()).isEqualTo(DepositStatus.PENDING);
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("40.000000");
        verify(transactions).updateById(transaction);
    }

    @Test
    void callbackRetryUsesTheSubTransactionIdentityAndHasNoEffects() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalCompletionService withdrawals =
                mock(WithdrawalCompletionService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                customers,
                ledger,
                referrals,
                withdrawals);

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setTransactionNo(TRANSACTION_NO);
        existing.setPaymentType(PaymentSubTransactionType.REPEAT);
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setPaymentNo("REPEAT-PAYMENT-1");
        existing.setAmount(new BigDecimal("60.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "60.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        verify(subTransactions, never()).insert(any());
        verify(deposits, never()).getById(any(), any(Boolean.class));
        verify(ledger, never()).append(any());
    }

    @Test
    void providerRetryOfAnAdminInitialCapturesTheProviderOrderAsDuplicate() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                mock(CustomerService.class),
                mock(CustomerLedgerService.class),
                mock(ReferralSettlementService.class),
                mock(WithdrawalCompletionService.class));

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setCompletionSource(PaymentCompletionSource.ADMIN);
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setId(88L);
        existing.setTransactionNo(TRANSACTION_NO);
        existing.setPaymentType(PaymentSubTransactionType.INITIAL);
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setAmount(new BigDecimal("40.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(existing);
        when(transactions.updateById(transaction)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.INITIAL,
                        "PROVIDER-PAYMENT-1",
                        "40.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        assertThat(result.getSubTransactionId()).isEqualTo(88L);
        assertThat(transaction.getProviderTransactionNo())
                .isEqualTo("PROVIDER-ORDER-1");
        verify(transactions).updateById(transaction);
        verify(deposits, never()).getById(any(), any(Boolean.class));
    }

    @Test
    void aDifferentProviderPaymentNumberForTheInitialIdentityConflicts() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                mock(CustomerService.class),
                mock(CustomerLedgerService.class),
                mock(ReferralSettlementService.class),
                mock(WithdrawalCompletionService.class));

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        transaction.setCompletionSource(PaymentCompletionSource.PROVIDER);
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setId(88L);
        existing.setTransactionNo(TRANSACTION_NO);
        existing.setPaymentType(PaymentSubTransactionType.INITIAL);
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setPaymentNo("PROVIDER-PAYMENT-1");
        existing.setAmount(new BigDecimal("40.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.INITIAL,
                        "PROVIDER-PAYMENT-2",
                        "40.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.CONFLICT);
        assertThat(result.getSubTransactionId()).isEqualTo(88L);
        verify(transactions, never()).updateById(transaction);
        verify(deposits, never()).getById(any(), any(Boolean.class));
    }

    @Test
    void transferRetryUsesOnlyTheSubTransactionIdentity() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        WithdrawalCompletionService withdrawals =
                mock(WithdrawalCompletionService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                mock(DepositRecordService.class),
                mock(CustomerService.class),
                mock(CustomerLedgerService.class),
                mock(ReferralSettlementService.class),
                withdrawals);

        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(10L);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setRefId(20L);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo(TRANSACTION_NO);
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setAmount(new BigDecimal("100.000000"));
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setId(88L);
        existing.setTransactionNo(TRANSACTION_NO);
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setPaymentNo("PROVIDER-PAYMENT-1");
        existing.setAmount(new BigDecimal("100.000000"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getFinalTransfer(TRANSACTION_NO))
                .thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                new VerifiedPaymentSubTransaction(
                        PaymentOperation.TRANSFER,
                        TRANSACTION_NO,
                        null,
                        PaymentSubTransactionOutcome.SUCCEEDED,
                        "PROVIDER-ORDER-1",
                        "PROVIDER-PAYMENT-1",
                        new BigDecimal("100.000000"),
                        PaymentCompletionSource.PROVIDER,
                        null,
                        null));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        assertThat(result.getSubTransactionId()).isEqualTo(88L);
        verify(withdrawals, never()).apply(any());
    }

    private PaymentSubTransactionApplication application(
            PaymentSubTransactionService subTransactions,
            PaymentTransactionService transactions,
            DepositRecordService deposits,
            CustomerService customers,
            CustomerLedgerService ledger,
            ReferralSettlementService referrals,
            WithdrawalCompletionService withdrawals) {
        return new PaymentSubTransactionApplication(
                subTransactions,
                transactions,
                deposits,
                customers,
                ledger,
                referrals,
                withdrawals,
                Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                mock(I18nMessageService.class));
    }

    private VerifiedPaymentSubTransaction providerCollection(
            PaymentSubTransactionType type,
            String paymentNo,
            String amount) {
        return new VerifiedPaymentSubTransaction(
                PaymentOperation.COLLECTION,
                TRANSACTION_NO,
                type,
                PaymentSubTransactionOutcome.SUCCEEDED,
                "PROVIDER-ORDER-1",
                paymentNo,
                new BigDecimal(amount),
                PaymentCompletionSource.PROVIDER,
                null,
                null);
    }

    private PaymentTransactionBo collectionTransaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(10L);
        transaction.setType(PaymentTransactionType.DEPOSIT);
        transaction.setRefId(20L);
        transaction.setOperation(PaymentOperation.COLLECTION);
        transaction.setTransactionNo(TRANSACTION_NO);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(new BigDecimal("100.000000"));
        return transaction;
    }

    private DepositBo deposit(
            String principal, String gift, String paidAmount) {
        DepositBo deposit = new DepositBo();
        deposit.setId(20L);
        deposit.setCustomerId(30L);
        deposit.setPrincipal(new BigDecimal(principal));
        deposit.setGift(new BigDecimal(gift));
        deposit.setPaidAmount(new BigDecimal(paidAmount));
        deposit.setStatus(DepositStatus.PENDING);
        return deposit;
    }
}
