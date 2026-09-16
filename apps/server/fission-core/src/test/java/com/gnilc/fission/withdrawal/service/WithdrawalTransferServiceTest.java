package com.gnilc.fission.withdrawal.service;

import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionService;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WithdrawalTransferServiceTest {
    private static final String TRANSACTION_NO =
            "PT20260831010203000000047";

    private final WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
    private final PaymentTransactionService paymentTransactions =
            mock(PaymentTransactionService.class);
    private final PaymentSubTransactionService paymentSubTransactions =
            mock(PaymentSubTransactionService.class);
    private WithdrawalTransferService transfers;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        transfers = new WithdrawalTransferService(
                withdrawalDao,
                mock(PaymentBankService.class),
                mock(PaymentChannelService.class),
                paymentSubTransactions,
                paymentTransactions,
                mock(ProviderCallbackUrlFactory.class),
                mock(WithdrawalReleaseService.class),
                mock(WithdrawalRecordService.class),
                mock(WithdrawalRecipientChangeLogService.class),
                mock(CustomerService.class),
                Clock.fixed(
                        Instant.parse("2026-08-31T01:02:03Z"),
                        ZoneOffset.UTC),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void acceptedInitiationPersistsTheProviderAcknowledgement() {
        PaymentTransactionBo transaction = activeAttempt();
        transaction.setErrorMsg("old diagnostic");
        WithdrawalBo withdrawal = initiatingWithdrawal();
        when(paymentTransactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactions.updateById(transaction)).thenReturn(true);
        when(withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null)).thenReturn(1);

        transfers.recordAccepted(
                new WithdrawalTransferService.AttemptHandle(TRANSACTION_NO),
                new TransferInitiationResult("PROVIDER-47"));

        assertThat(transaction.getProviderTransactionNo())
                .isEqualTo("PROVIDER-47");
        assertThat(transaction.getErrorMsg()).isNull();
        verify(paymentTransactions).updateById(transaction);
        verify(withdrawalDao).transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null);
    }

    @Test
    void missingWithdrawalRejectsTheResultWithoutAnyWrite() {
        PaymentTransactionBo transaction = activeAttempt();
        when(paymentTransactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(null);

        assertThatThrownBy(() -> transfers.recordAccepted(
                new WithdrawalTransferService.AttemptHandle(TRANSACTION_NO),
                new TransferInitiationResult("PROVIDER-47")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal was not found.");

        verify(paymentTransactions, never()).updateById(transaction);
        verify(withdrawalDao, never()).transitionStatus(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidProviderOutcomes")
    void invalidProviderOutcomeIdentifiesTheFactBeforeLocking(
            String scenario,
            VerifiedPaymentSubTransaction command,
            String message) {
        assertThatThrownBy(() -> transfers.applyProviderOutcome(command))
                .isInstanceOf(PaymentChannelStrategyContractException.class)
                .hasMessage(message);

        verifyNoInteractions(
                withdrawalDao, paymentTransactions, paymentSubTransactions);
    }

    @Test
    void wholeProviderOutcomePreservesItsNumericAmount() {
        PaymentTransactionBo transaction = activeAttempt();
        transaction.setAmount(new BigDecimal("100.000000"));
        WithdrawalBo withdrawal = initiatingWithdrawal();
        withdrawal.setNetAmount(new BigDecimal("100.000000"));
        when(paymentTransactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentSubTransactions.insert(any())).thenReturn(true);
        when(withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFER_RETRY_PENDING,
                null,
                null,
                null)).thenReturn(1);
        when(paymentTransactions.updateById(transaction)).thenReturn(true);

        PaymentSubTransactionResult result = transfers.applyProviderOutcome(
                outcome(
                        PaymentOperation.TRANSFER,
                        null,
                        PaymentSubTransactionOutcome.FAILED,
                        new BigDecimal("100"),
                        PaymentCompletionSource.PROVIDER,
                        "PROVIDER-1",
                        "PAY-1"));

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        ArgumentCaptor<PaymentSubTransactionBo> saved =
                ArgumentCaptor.forClass(PaymentSubTransactionBo.class);
        verify(paymentSubTransactions).insert(saved.capture());
        assertThat(saved.getValue().getProviderAmount()).isEqualByComparingTo("100.00");
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("100.00");
    }

    @Test
    void fractionalProviderOutcomeAmountIsRejectedWithoutOutcomeWrites() {
        PaymentTransactionBo transaction = activeAttempt();
        transaction.setAmount(new BigDecimal("100.000000"));
        WithdrawalBo withdrawal = initiatingWithdrawal();
        withdrawal.setNetAmount(new BigDecimal("100.000000"));
        when(paymentTransactions.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);

        assertThatThrownBy(() -> transfers.applyProviderOutcome(
                outcome(
                        PaymentOperation.TRANSFER,
                        null,
                        PaymentSubTransactionOutcome.FAILED,
                        new BigDecimal("100.010000"),
                        PaymentCompletionSource.PROVIDER,
                        "PROVIDER-1",
                        "PAY-1")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Sub-Transaction input is invalid.");

        verifyNoInteractions(paymentSubTransactions);
        verify(paymentTransactions, never()).updateById(any());
        verify(withdrawalDao, never()).transitionStatus(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void reconciliationUsesWithdrawalLanguageForInvalidInput() {
        assertThatThrownBy(() -> transfers.reconcileOutcome(
                7L, TRANSACTION_NO, null, 77L, "Provider portal confirmed"))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Confirmation evidence is optional; when provided, use at most 500 characters without boundary whitespace.");

        verifyNoInteractions(
                withdrawalDao, paymentTransactions, paymentSubTransactions);
    }

    @Test
    void missingCurrentAdminIsAnInternalRecipientContractFailure() {
        assertThatThrownBy(() -> transfers.replaceRecipient(
                7L,
                22L,
                "Ada After",
                "0123456789",
                "Provider portal confirmed",
                null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Current Admin User is missing");

        verifyNoInteractions(
                withdrawalDao, paymentTransactions, paymentSubTransactions);
    }

    @ParameterizedTest
    @ValueSource(strings = {"providerTransactionNo", "paymentNo", "outcome", "providerAmount", "paymentType",
            "paymentTransactionStatus", "withdrawalStatus", "duplicate", "adminConfirmation"})
    void finalOutcomeDiagnosticsDescribeOnlyActualConflicts(String scenario) {
        PaymentTransactionBo transaction = activeAttempt();
        transaction.setAmount(new BigDecimal("100"));
        transaction.setProviderTransactionNo("PROVIDER-1");
        WithdrawalBo withdrawal = initiatingWithdrawal();
        withdrawal.setNetAmount(new BigDecimal("100"));
        PaymentSubTransactionBo existing = new PaymentSubTransactionBo();
        existing.setId(88L);
        existing.setPaymentNo("PAY-1");
        existing.setOutcome(PaymentSubTransactionOutcome.FAILED);
        existing.setProviderAmount(new BigDecimal("100.000000"));
        switch (scenario) {
            case "providerTransactionNo" -> transaction.setProviderTransactionNo("OTHER-PROVIDER");
            case "paymentNo" -> existing.setPaymentNo("OTHER-PAYMENT");
            case "outcome" -> existing.setOutcome(PaymentSubTransactionOutcome.SUCCEEDED);
            case "providerAmount" -> existing.setProviderAmount(new BigDecimal("101"));
            case "paymentType" -> existing.setPaymentType(PaymentSubTransactionType.REPEAT);
            case "paymentTransactionStatus" -> transaction.setStatus(PaymentTransactionStatus.COMPLETED);
            case "withdrawalStatus" -> withdrawal.setStatus(WithdrawalStatus.PENDING);
            case "adminConfirmation" -> {
                transaction.setCompletionSource(PaymentCompletionSource.ADMIN);
                existing.setPaymentNo(null);
            }
        }
        boolean statusConflict = scenario.endsWith("Status");
        when(paymentTransactions.getByTransactionNo(TRANSACTION_NO, true)).thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentSubTransactions.getFinalTransfer(TRANSACTION_NO)).thenReturn(statusConflict ? null : existing);
        boolean duplicate = scenario.equals("duplicate") || scenario.equals("adminConfirmation");
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO, WithdrawalTransferService.class.getName())) {
            PaymentSubTransactionResult result = transfers.applyProviderOutcome(outcome(
                    PaymentOperation.TRANSFER, null, PaymentSubTransactionOutcome.FAILED, new BigDecimal("100"),
                    PaymentCompletionSource.PROVIDER, "PROVIDER-1", "PAY-1"));
            assertThat(result.getStatus()).isEqualTo(duplicate
                    ? PaymentSubTransactionStatus.DUPLICATE : PaymentSubTransactionStatus.CONFLICT);
            if (duplicate) {
                assertThat(capture.messages(Level.WARN)).isEmpty();
            } else {
                assertThat(capture.messages(Level.WARN)).singleElement().asString()
                        .contains("event=payment.subtransaction.conflict", "transactionNo=" + TRANSACTION_NO,
                                "source=PROVIDER", "field=" + scenario, "expected=", "actual=");
                if (scenario.equals("providerAmount")) {
                    assertThat(capture.messages()).contains("field=providerAmount expected=101 actual=100");
                }
            }
        }
        verify(paymentSubTransactions, never()).insert(any());
        verify(paymentTransactions, never()).updateById(any());
    }

    private static Stream<Arguments> invalidProviderOutcomes() {
        return Stream.of(
                Arguments.of(
                        "missing command",
                        null,
                        "Transfer outcome command is missing"),
                Arguments.of(
                        "wrong operation",
                        outcome(
                                PaymentOperation.COLLECTION,
                                null,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                new BigDecimal("100"),
                                PaymentCompletionSource.PROVIDER,
                                "PROVIDER-1",
                                "PAY-1"),
                        "Transfer outcome Payment Operation must be TRANSFER"),
                Arguments.of(
                        "Payment Type present",
                        outcome(
                                PaymentOperation.TRANSFER,
                                PaymentSubTransactionType.INITIAL,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                new BigDecimal("100"),
                                PaymentCompletionSource.PROVIDER,
                                "PROVIDER-1",
                                "PAY-1"),
                        "Transfer outcome Payment Type must be absent"),
                Arguments.of(
                        "missing outcome",
                        outcome(
                                PaymentOperation.TRANSFER,
                                null,
                                null,
                                new BigDecimal("100"),
                                PaymentCompletionSource.PROVIDER,
                                "PROVIDER-1",
                                "PAY-1"),
                        "Transfer outcome is missing"),
                Arguments.of(
                        "missing Amount",
                        outcome(
                                PaymentOperation.TRANSFER,
                                null,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                null,
                                PaymentCompletionSource.PROVIDER,
                                "PROVIDER-1",
                                "PAY-1"),
                        "Transfer outcome Amount is missing"),
                Arguments.of(
                        "wrong Completion Source",
                        outcome(
                                PaymentOperation.TRANSFER,
                                null,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                new BigDecimal("100"),
                                PaymentCompletionSource.ADMIN,
                                "PROVIDER-1",
                                "PAY-1"),
                        "Transfer outcome Completion Source must be PROVIDER"),
                Arguments.of(
                        "missing Provider Transaction Number",
                        outcome(
                                PaymentOperation.TRANSFER,
                                null,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                new BigDecimal("100"),
                                PaymentCompletionSource.PROVIDER,
                                null,
                                "PAY-1"),
                        "Transfer outcome Provider Transaction Number is missing"),
                Arguments.of(
                        "missing Payment Number",
                        outcome(
                                PaymentOperation.TRANSFER,
                                null,
                                PaymentSubTransactionOutcome.SUCCEEDED,
                                new BigDecimal("100"),
                                PaymentCompletionSource.PROVIDER,
                                "PROVIDER-1",
                                null),
                        "Transfer outcome Payment Number is missing"));
    }

    private static VerifiedPaymentSubTransaction outcome(
            PaymentOperation operation,
            PaymentSubTransactionType paymentType,
            PaymentSubTransactionOutcome outcome,
            BigDecimal amount,
            PaymentCompletionSource source,
            String providerTransactionNo,
            String paymentNo) {
        return new VerifiedPaymentSubTransaction(
                operation,
                TRANSACTION_NO,
                paymentType,
                outcome,
                providerTransactionNo,
                paymentNo,
                amount,
                source,
                null,
                null);
    }

    private PaymentTransactionBo activeAttempt() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(8L);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setRefId(7L);
        transaction.setTransactionNo(TRANSACTION_NO);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        return transaction;
    }

    private WithdrawalBo initiatingWithdrawal() {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setStatus(WithdrawalStatus.TRANSFER_INITIATING);
        return withdrawal;
    }
}
