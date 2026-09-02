package com.gnilc.fission.payment.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.service.DepositRecordService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.referral.service.ReferralSettlementService;
import com.gnilc.fission.withdrawal.service.WithdrawalTransferService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PaymentSubTransactionApplicationTest {
    private static final String TRANSACTION_NO =
            "PT20260826010203000000000";
    private static final Instant APPLIED_AT =
            Instant.parse("2026-08-26T01:02:03Z");

    @Test
    void initialCollectionCreditsTheActualAmountAndCompletesTheParent() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        DepositRecordService depositRecordService = mock(DepositRecordService.class);
        CustomerService customerService = mock(CustomerService.class);
        CustomerBalanceMovementService customerBalanceMovementService =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referralSettlementService =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawalTransferService =
                mock(WithdrawalTransferService.class);
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        PaymentSubTransactionApplication application =
                new PaymentSubTransactionApplication(
                        paymentSubTransactionService,
                        paymentTransactionService,
                        depositRecordService,
                        customerService,
                        customerBalanceMovementService,
                        referralSettlementService,
                        withdrawalTransferService,
                        immediateTransactions(),
                        Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                        i18nMessageService);

        PaymentTransactionBo transaction = collectionTransaction();
        DepositBo deposit = deposit("100.000000", "5.000000", "0.000000");
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(paymentSubTransactionService.getInitial(TRANSACTION_NO)).thenReturn(null);
        when(depositRecordService.getById(20L, true)).thenReturn(deposit);
        when(customerService.getCustomer(30L)).thenReturn(customer);
        when(paymentSubTransactionService.insert(any())).thenReturn(true);
        when(customerService.increaseDepositTotal(
                30L, new BigDecimal("40.000000"))).thenReturn(true);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);
        when(depositRecordService.updateById(deposit)).thenReturn(true);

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
        verify(customerBalanceMovementService).apply(
                30L,
                LedgerType.DEPOSIT,
                new BigDecimal("40.000000"),
                "20");
        verify(customerService).increaseDepositTotal(
                30L, new BigDecimal("40.000000"));
        verify(referralSettlementService).settle(
                customer, new BigDecimal("40.000000"), "20");
    }

    @Test
    void repeatCollectionCrossesTheTargetAndAwardsGiftOnce() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        DepositRecordService depositRecordService = mock(DepositRecordService.class);
        CustomerService customerService = mock(CustomerService.class);
        CustomerBalanceMovementService customerBalanceMovementService =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referralSettlementService =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawalTransferService =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                paymentSubTransactionService,
                paymentTransactionService,
                depositRecordService,
                customerService,
                customerBalanceMovementService,
                referralSettlementService,
                withdrawalTransferService);

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        DepositBo deposit = deposit("100.000000", "5.000000", "40.000000");
        deposit.setStatus(DepositStatus.PAID);
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(paymentSubTransactionService.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(null);
        when(depositRecordService.getById(20L, true)).thenReturn(deposit);
        when(customerService.getCustomer(30L)).thenReturn(customer);
        when(paymentSubTransactionService.insert(any())).thenReturn(true);
        when(customerService.increaseDepositTotal(
                30L, new BigDecimal("60.000000"))).thenReturn(true);
        when(depositRecordService.updateById(deposit)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "60.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("100.000000");
        org.mockito.InOrder movementOrder = inOrder(customerBalanceMovementService);
        movementOrder.verify(customerBalanceMovementService).apply(
                30L, LedgerType.DEPOSIT, new BigDecimal("60.000000"), "20");
        movementOrder.verify(customerBalanceMovementService).apply(
                30L, LedgerType.DEPOSIT_GIFT, new BigDecimal("5.000000"), "20");
        verify(customerService).increaseDepositTotal(
                30L, new BigDecimal("60.000000"));
        verify(paymentTransactionService, never()).updateById(transaction);
    }

    @Test
    void repeatCollectionBeforeInitialPersistsTheProviderOrderWithoutCompletingParent() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        DepositRecordService depositRecordService = mock(DepositRecordService.class);
        CustomerService customerService = mock(CustomerService.class);
        CustomerBalanceMovementService customerBalanceMovementService =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referralSettlementService =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawalTransferService =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                paymentSubTransactionService,
                paymentTransactionService,
                depositRecordService,
                customerService,
                customerBalanceMovementService,
                referralSettlementService,
                withdrawalTransferService);

        PaymentTransactionBo transaction = collectionTransaction();
        DepositBo deposit = deposit("100.000000", "5.000000", "0.000000");
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(paymentSubTransactionService.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(null);
        when(depositRecordService.getById(20L, true)).thenReturn(deposit);
        when(customerService.getCustomer(30L)).thenReturn(customer);
        when(paymentSubTransactionService.insert(any())).thenReturn(true);
        when(customerService.increaseDepositTotal(
                30L, new BigDecimal("40.000000"))).thenReturn(true);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);
        when(depositRecordService.updateById(deposit)).thenReturn(true);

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
        verify(customerBalanceMovementService).apply(
                30L, LedgerType.DEPOSIT, new BigDecimal("40.000000"), "20");
        verify(customerService).increaseDepositTotal(
                30L, new BigDecimal("40.000000"));
        verify(paymentTransactionService).updateById(transaction);
    }

    @Test
    void callbackRetryUsesTheSubTransactionIdentityAndHasNoEffects() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        DepositRecordService depositRecordService = mock(DepositRecordService.class);
        CustomerService customerService = mock(CustomerService.class);
        CustomerBalanceMovementService customerBalanceMovementService =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referralSettlementService =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawalTransferService =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                paymentSubTransactionService,
                paymentTransactionService,
                depositRecordService,
                customerService,
                customerBalanceMovementService,
                referralSettlementService,
                withdrawalTransferService);

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setTransactionNo(TRANSACTION_NO);
        existing.setPaymentType(PaymentSubTransactionType.REPEAT);
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setPaymentNo("REPEAT-PAYMENT-1");
        existing.setAmount(new BigDecimal("60.000000"));
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(paymentSubTransactionService.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "60.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        verify(paymentSubTransactionService, never()).insert(any());
        verify(depositRecordService, never()).getById(any(), any(Boolean.class));
        verify(customerBalanceMovementService, never()).apply(any(), any(), any(), any());
    }

    @Test
    void providerRetryOfAnAdminInitialCapturesTheProviderOrderAsDuplicate() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        DepositRecordService depositRecordService = mock(DepositRecordService.class);
        PaymentSubTransactionApplication application = application(
                paymentSubTransactionService,
                paymentTransactionService,
                depositRecordService,
                mock(CustomerService.class),
                mock(CustomerBalanceMovementService.class),
                mock(ReferralSettlementService.class),
                mock(WithdrawalTransferService.class));

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setCompletionSource(PaymentCompletionSource.ADMIN);
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setId(88L);
        existing.setTransactionNo(TRANSACTION_NO);
        existing.setPaymentType(PaymentSubTransactionType.INITIAL);
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setAmount(new BigDecimal("40.000000"));
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(paymentSubTransactionService.getInitial(TRANSACTION_NO)).thenReturn(existing);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);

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
        verify(paymentTransactionService).updateById(transaction);
        verify(depositRecordService, never()).getById(any(), any(Boolean.class));
    }

    @Test
    void aDifferentProviderPaymentNumberForTheInitialIdentityConflicts() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        DepositRecordService depositRecordService = mock(DepositRecordService.class);
        PaymentSubTransactionApplication application = application(
                paymentSubTransactionService,
                paymentTransactionService,
                depositRecordService,
                mock(CustomerService.class),
                mock(CustomerBalanceMovementService.class),
                mock(ReferralSettlementService.class),
                mock(WithdrawalTransferService.class));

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
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(paymentSubTransactionService.getInitial(TRANSACTION_NO)).thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.INITIAL,
                        "PROVIDER-PAYMENT-2",
                        "40.000000"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.CONFLICT);
        assertThat(result.getSubTransactionId()).isEqualTo(88L);
        verify(paymentTransactionService, never()).updateById(transaction);
        verify(depositRecordService, never()).getById(any(), any(Boolean.class));
    }

    @Test
    void transferRoutesBeforeAnyOuterTransactionRowLock() {
        PaymentSubTransactionService paymentSubTransactionService =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        WithdrawalTransferService withdrawalTransferService =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                paymentSubTransactionService,
                paymentTransactionService,
                mock(DepositRecordService.class),
                mock(CustomerService.class),
                mock(CustomerBalanceMovementService.class),
                mock(ReferralSettlementService.class),
                withdrawalTransferService);

        VerifiedPaymentSubTransaction command =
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
                        null);
        PaymentSubTransactionResult expected = new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.DUPLICATE, 88L);
        when(withdrawalTransferService.applyProviderOutcome(command)).thenReturn(expected);

        PaymentSubTransactionResult result = application.apply(command);

        assertThat(result).isSameAs(expected);
        verify(withdrawalTransferService).applyProviderOutcome(command);
        verify(paymentTransactionService, never()).getByTransactionNo(any(), any(Boolean.class));
        verifyNoInteractions(paymentSubTransactionService);
    }

    private PaymentSubTransactionApplication application(
            PaymentSubTransactionService paymentSubTransactionService,
            PaymentTransactionService paymentTransactionService,
            DepositRecordService depositRecordService,
            CustomerService customerService,
            CustomerBalanceMovementService customerBalanceMovementService,
            ReferralSettlementService referralSettlementService,
            WithdrawalTransferService withdrawalTransferService) {
        return new PaymentSubTransactionApplication(
                paymentSubTransactionService,
                paymentTransactionService,
                depositRecordService,
                customerService,
                customerBalanceMovementService,
                referralSettlementService,
                withdrawalTransferService,
                immediateTransactions(),
                Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                mock(I18nMessageService.class));
    }

    private TransactionTemplate immediateTransactions() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(
                    org.springframework.transaction.support.TransactionCallback<T> action) {
                return action.doInTransaction(new SimpleTransactionStatus());
            }
        };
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
