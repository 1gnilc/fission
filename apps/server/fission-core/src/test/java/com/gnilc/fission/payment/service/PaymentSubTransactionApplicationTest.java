package com.gnilc.fission.payment.service;

import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;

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
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.withdrawal.service.WithdrawalTransferService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 隔离验证子交易身份、逐笔金额应用和业务编排；真实事务、行锁和回滚另由集成测试验证。 */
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
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawals =
                mock(WithdrawalTransferService.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        PaymentSubTransactionApplication application =
                new PaymentSubTransactionApplication(
                        subTransactions,
                        transactions,
                        deposits,
                        customers,
                        movements,
                        referrals,
                        withdrawals,
                        immediateTransactions(),
                        Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                        messages);

        PaymentTransactionBo transaction = collectionTransaction();
        DepositBo deposit = deposit("100.00", "5.00", "0.00");
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(null);
        when(deposits.getById(20L, true)).thenReturn(deposit);
        when(customers.getCustomer(30L)).thenReturn(customer);
        when(subTransactions.insert(any())).thenReturn(true);
        when(customers.increaseDepositTotal(
                30L, new BigDecimal("40.00"))).thenReturn(true);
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
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("40.00");
        assertThat(deposit.getStatus()).isEqualTo(DepositStatus.PAID);
        assertThat(deposit.getPaidTime()).isEqualTo(APPLIED_AT);
        assertThat(transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.COMPLETED);
        verify(movements).apply(
                30L,
                LedgerType.DEPOSIT,
                new BigDecimal("40.00"),
                "20");
        verify(customers).increaseDepositTotal(
                30L, new BigDecimal("40.00"));
        verify(referrals).settle(
                customer, new BigDecimal("40.00"), "20");
    }

    @Test
    void repeatCollectionCrossesTheTargetAndAwardsGiftOnce() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawals =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                customers,
                movements,
                referrals,
                withdrawals);

        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        DepositBo deposit = deposit("100.00", "5.00", "40.00");
        deposit.setStatus(DepositStatus.PAID);
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(null);
        when(deposits.getById(20L, true)).thenReturn(deposit);
        when(customers.getCustomer(30L)).thenReturn(customer);
        when(subTransactions.insert(any())).thenReturn(true);
        when(customers.increaseDepositTotal(
                30L, new BigDecimal("60.00"))).thenReturn(true);
        when(deposits.updateById(deposit)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "60.00"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("100.00");
        org.mockito.InOrder movementOrder = inOrder(movements);
        movementOrder.verify(movements).apply(
                30L, LedgerType.DEPOSIT, new BigDecimal("60.00"), "20");
        movementOrder.verify(movements).apply(
                30L, LedgerType.DEPOSIT_GIFT, new BigDecimal("5.00"), "20");
        verify(customers).increaseDepositTotal(
                30L, new BigDecimal("60.00"));
        verify(transactions, never()).updateById(transaction);
    }

    /**
     * 验证乱序 REPEAT 的金额应用及父状态保持待处理。
     * <p>推荐结算在此被替换，测试不覆盖 ever_deposited 的真实触发时机，也不能据此宣称该契约已被验证。</p>
     */
    @Test
    void repeatCollectionBeforeInitialPersistsTheProviderOrderWithoutCompletingParent() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawals =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                customers,
                movements,
                referrals,
                withdrawals);

        PaymentTransactionBo transaction = collectionTransaction();
        DepositBo deposit = deposit("100.00", "5.00", "0.00");
        CustomerBo customer = new CustomerBo();
        customer.setId(30L);
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(null);
        when(deposits.getById(20L, true)).thenReturn(deposit);
        when(customers.getCustomer(30L)).thenReturn(customer);
        when(subTransactions.insert(any())).thenReturn(true);
        when(customers.increaseDepositTotal(
                30L, new BigDecimal("40.00"))).thenReturn(true);
        when(transactions.updateById(transaction)).thenReturn(true);
        when(deposits.updateById(deposit)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "40.00"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(transaction.getProviderTransactionNo())
                .isEqualTo("PROVIDER-ORDER-1");
        assertThat(transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.IN_PROGRESS);
        assertThat(deposit.getStatus()).isEqualTo(DepositStatus.PENDING);
        assertThat(deposit.getPaidAmount()).isEqualByComparingTo("40.00");
        verify(movements).apply(
                30L, LedgerType.DEPOSIT, new BigDecimal("40.00"), "20");
        verify(customers).increaseDepositTotal(
                30L, new BigDecimal("40.00"));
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
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawals =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                deposits,
                customers,
                movements,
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
        existing.setAmount(new BigDecimal("60.00"));
        existing.setProviderAmount(new BigDecimal("60.00"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getByPaymentNo(
                TRANSACTION_NO, "REPEAT-PAYMENT-1")).thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.REPEAT,
                        "REPEAT-PAYMENT-1",
                        "60.00"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        verify(subTransactions, never()).insert(any());
        verify(deposits, never()).getById(any(), any(Boolean.class));
        verify(movements, never()).apply(any(), any(), any(), any());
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
        existing.setAmount(new BigDecimal("40.00"));
        existing.setProviderAmount(new BigDecimal("40.00"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(existing);
        when(transactions.updateById(transaction)).thenReturn(true);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.INITIAL,
                        "PROVIDER-PAYMENT-1",
                        "40.00"));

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
        existing.setAmount(new BigDecimal("40.00"));
        existing.setProviderAmount(new BigDecimal("40.00"));
        when(transactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(existing);

        PaymentSubTransactionResult result = application.apply(
                providerCollection(
                        PaymentSubTransactionType.INITIAL,
                        "PROVIDER-PAYMENT-2",
                        "40.00"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.CONFLICT);
        assertThat(result.getSubTransactionId()).isEqualTo(88L);
        verify(transactions, never()).updateById(transaction);
        verify(deposits, never()).getById(any(), any(Boolean.class));
    }

    @Test
    void transferRoutesBeforeAnyOuterTransactionRowLock() {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        WithdrawalTransferService withdrawals =
                mock(WithdrawalTransferService.class);
        PaymentSubTransactionApplication application = application(
                subTransactions,
                transactions,
                mock(DepositRecordService.class),
                mock(CustomerService.class),
                mock(CustomerBalanceMovementService.class),
                mock(ReferralSettlementService.class),
                withdrawals);

        VerifiedPaymentSubTransaction command =
                new VerifiedPaymentSubTransaction(
                        PaymentOperation.TRANSFER,
                        TRANSACTION_NO,
                        null,
                        PaymentSubTransactionOutcome.SUCCEEDED,
                        "PROVIDER-ORDER-1",
                        "PROVIDER-PAYMENT-1",
                        new BigDecimal("100.00"),
                        PaymentCompletionSource.PROVIDER,
                        null,
                        null);
        PaymentSubTransactionResult expected = new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.DUPLICATE, 88L);
        when(withdrawals.applyProviderOutcome(command)).thenReturn(expected);

        PaymentSubTransactionResult result = application.apply(command);

        assertThat(result).isSameAs(expected);
        verify(withdrawals).applyProviderOutcome(command);
        verify(transactions, never()).getByTransactionNo(any(), any(Boolean.class));
        verifyNoInteractions(subTransactions);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidCommands")
    void invalidCommandIdentifiesTheFactBeforeAnyCollaboration(
            String scenario,
            VerifiedPaymentSubTransaction command,
            String message) {
        PaymentSubTransactionService subTransactions =
                mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        ReferralSettlementService referrals =
                mock(ReferralSettlementService.class);
        WithdrawalTransferService withdrawals =
                mock(WithdrawalTransferService.class);
        TransactionTemplate transactionTemplate = mock(TransactionTemplate.class);
        PaymentSubTransactionApplication application =
                new PaymentSubTransactionApplication(
                        subTransactions,
                        transactions,
                        deposits,
                        customers,
                        movements,
                        referrals,
                        withdrawals,
                        transactionTemplate,
                        Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                        mock(I18nMessageService.class));

        assertThatThrownBy(() -> application.apply(command))
                .isInstanceOf(PaymentChannelStrategyContractException.class)
                .hasMessage(message)
                .hasMessageNotContaining("provider-sensitive-value")
                .hasMessageNotContaining("secret=do-not-log");

        verifyNoInteractions(
                subTransactions,
                transactions,
                deposits,
                customers,
                movements,
                referrals,
                withdrawals,
                transactionTemplate);
    }

    private static Stream<Arguments> invalidCommands() {
        return Stream.of(
                Arguments.of(
                        "missing command",
                        null,
                        "Payment Sub-Transaction command is missing"),
                Arguments.of(
                        "missing operation",
                        command(
                                null, PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "provider-sensitive-value", "PAY-1",
                                new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Sub-Transaction Payment Operation is missing"),
                Arguments.of(
                        "invalid transaction number",
                        new VerifiedPaymentSubTransaction(
                                PaymentOperation.COLLECTION,
                                "invalid",
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "provider-sensitive-value",
                                "PAY-1",
                                new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER,
                                null,
                                null),
                        "Payment Sub-Transaction Payment Transaction Number is invalid"),
                Arguments.of(
                        "missing outcome",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                null,
                                "provider-sensitive-value", "PAY-1",
                                new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Sub-Transaction Outcome is missing"),
                Arguments.of(
                        "missing amount",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "provider-sensitive-value", "PAY-1",
                                null,
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Sub-Transaction Amount is invalid"),
                Arguments.of(
                        "non-positive amount",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "provider-sensitive-value", "PAY-1",
                                BigDecimal.ZERO,
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Sub-Transaction Amount is invalid"),
                Arguments.of(
                        "excessive amount scale",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "provider-sensitive-value", "PAY-1",
                                new BigDecimal("1.0000001"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Sub-Transaction Amount is invalid"),
                Arguments.of(
                        "missing source",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "provider-sensitive-value", "PAY-1",
                                new BigDecimal("10"), null, null, null),
                        "Payment Sub-Transaction Completion Source is missing"),
                Arguments.of(
                        "invalid Provider Transaction Number",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                " provider-sensitive-value", "PAY-1",
                                new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Provider Transaction Number is invalid"),
                Arguments.of(
                        "invalid Payment Number",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "PROVIDER-1", " PAY-1",
                                new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Number is invalid"),
                Arguments.of(
                        "Provider source missing Provider Transaction Number",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                null, "PAY-1", new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Provider Transaction Number is missing"),
                Arguments.of(
                        "Provider source missing Payment Number",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "PROVIDER-1", null, new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Payment Number is missing"),
                Arguments.of(
                        "Provider source includes Admin User",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "PROVIDER-1", "PAY-1", new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, 7L, null),
                        "Provider completion Admin User ID must be absent"),
                Arguments.of(
                        "Provider source includes reason",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "PROVIDER-1", "PAY-1", new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER,
                                null, "secret=do-not-log"),
                        "Provider completion reason must be absent"),
                Arguments.of(
                        "Admin source missing Admin User",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                null, null, new BigDecimal("10"),
                                PaymentCompletionSource.ADMIN, null, "confirmed"),
                        "Admin completion Admin User ID is invalid"),
                Arguments.of(
                        "Admin source includes Payment Number",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                null, "PAY-1", new BigDecimal("10"),
                                PaymentCompletionSource.ADMIN, 7L, "confirmed"),
                        "Admin completion Payment Number must be absent"),
                Arguments.of(
                        "Admin source invalid reason",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                null, null, new BigDecimal("10"),
                                PaymentCompletionSource.ADMIN, 7L, " confirmed"),
                        "Admin completion reason is invalid"),
                Arguments.of(
                        "Collection source missing Payment Type",
                        command(
                                PaymentOperation.COLLECTION,
                                null,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                "PROVIDER-1", "PAY-1", new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Collection Payment Type is missing"),
                Arguments.of(
                        "Collection source has unsuccessful outcome",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.FAILED,
                                "PROVIDER-1", "PAY-1", new BigDecimal("10"),
                                PaymentCompletionSource.PROVIDER, null, null),
                        "Collection Payment Outcome must be SUCCEEDED"),
                Arguments.of(
                        "Admin Collection uses REPEAT",
                        command(
                                PaymentOperation.COLLECTION,
                                PaymentSubTransactionType.REPEAT,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                null, null, new BigDecimal("10"),
                                PaymentCompletionSource.ADMIN, 7L, "confirmed"),
                        "Admin Collection Payment Type must be INITIAL"));
    }

    private static VerifiedPaymentSubTransaction command(
            PaymentOperation operation,
            PaymentSubTransactionType paymentType,
            PaymentSubTransactionOutcome outcome,
            String providerTransactionNo,
            String paymentNo,
            BigDecimal amount,
            PaymentCompletionSource source,
            Long adminId,
            String reason) {
        return new VerifiedPaymentSubTransaction(
                operation,
                TRANSACTION_NO,
                paymentType,
                outcome,
                providerTransactionNo,
                paymentNo,
                amount,
                source,
                adminId,
                reason);
    }

    @ParameterizedTest
    @ValueSource(strings = {"paymentNo", "outcome", "providerAmount", "paymentType", "duplicate", "adminConfirmation"})
    void collectionConflictDiagnosticsPreserveNumericAndAdminConfirmationRules(String scenario) {
        PaymentSubTransactionService subTransactions = mock(PaymentSubTransactionService.class);
        PaymentTransactionService transactions = mock(PaymentTransactionService.class);
        DepositRecordService deposits = mock(DepositRecordService.class);
        PaymentSubTransactionApplication application = application(subTransactions, transactions, deposits,
                mock(CustomerService.class), mock(CustomerBalanceMovementService.class),
                mock(ReferralSettlementService.class), mock(WithdrawalTransferService.class));
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setProviderTransactionNo("PROVIDER-ORDER-1");
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setId(88L);
        existing.setPaymentType(PaymentSubTransactionType.INITIAL);
        existing.setPaymentNo("PAY-1");
        existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
        existing.setProviderAmount(new BigDecimal("40.000000"));
        switch (scenario) {
            case "paymentNo" -> existing.setPaymentNo("OTHER-PAYMENT");
            case "outcome" -> existing.setOutcome(PaymentSubTransactionOutcome.FAILED);
            case "providerAmount" -> existing.setProviderAmount(new BigDecimal("41"));
            case "paymentType" -> existing.setPaymentType(PaymentSubTransactionType.REPEAT);
            case "adminConfirmation" -> {
                transaction.setCompletionSource(PaymentCompletionSource.ADMIN);
                existing.setPaymentNo(null);
            }
        }
        when(transactions.getByTransactionNo(TRANSACTION_NO, true)).thenReturn(transaction);
        when(subTransactions.getInitial(TRANSACTION_NO)).thenReturn(existing);
        boolean duplicate = scenario.equals("duplicate") || scenario.equals("adminConfirmation");
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            PaymentSubTransactionResult result = application.apply(
                    providerCollection(PaymentSubTransactionType.INITIAL, "PAY-1", "40"));
            assertThat(result.getStatus()).isEqualTo(duplicate
                    ? PaymentSubTransactionStatus.DUPLICATE : PaymentSubTransactionStatus.CONFLICT);
            if (duplicate) {
                assertThat(capture.messages(Level.WARN)).isEmpty();
            } else {
                assertThat(capture.messages(Level.WARN)).singleElement().asString()
                        .contains("event=payment.subtransaction.conflict", "transactionNo=" + TRANSACTION_NO,
                                "subTransactionId=88", "field=" + scenario, "expected=", "actual=");
                if (scenario.equals("providerAmount")) {
                    assertThat(capture.messages()).contains("field=providerAmount expected=41 actual=40");
                }
            }
        }
        verify(subTransactions, never()).insert(any());
        verify(transactions, never()).updateById(any());
        verifyNoInteractions(deposits);
    }

    private PaymentSubTransactionApplication application(
            PaymentSubTransactionService subTransactions,
            PaymentTransactionService transactions,
            DepositRecordService deposits,
            CustomerService customers,
            CustomerBalanceMovementService movements,
            ReferralSettlementService referrals,
            WithdrawalTransferService withdrawals) {
        return new PaymentSubTransactionApplication(
                subTransactions,
                transactions,
                deposits,
                customers,
                movements,
                referrals,
                withdrawals,
                immediateTransactions(),
                Clock.fixed(APPLIED_AT, ZoneOffset.UTC),
                mock(I18nMessageService.class));
    }

    /** 同步运行事务回调的单测替身，不连接数据库，也不证明 Spring 传播级别、行锁或回滚。 */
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
        transaction.setAmount(new BigDecimal("100.00"));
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
