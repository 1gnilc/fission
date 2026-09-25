package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Value;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@TestPropertySource(properties =
        "app.payment.callback-base-url=https://api.example.test")
class WithdrawalTransferServiceIT {
    private static final AtomicLong CASE_SEQUENCE =
            new AtomicLong(Math.floorMod(System.nanoTime(), 100_000L));

    @Autowired private WithdrawalTransferService transfers;
    @Autowired private WithdrawalTransferInitiationExecutor initiationExecutor;
    @Autowired private PaymentSubTransactionApplication paymentResults;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;

    private Long customerId;
    private Long paymentBankId;
    private Long replacementPaymentBankId;
    private Long paymentChannelId;
    private Long withdrawalId;

    @AfterEach
    void removeCaseData() {
        if (withdrawalId != null) {
            List<String> transactionNumbers = jdbc.queryForList("""
                    SELECT transaction_no
                      FROM nv_payment_transaction
                     WHERE type = 'WITHDRAWAL' AND ref_id = ?
                    """, String.class, withdrawalId);
            for (String transactionNo : transactionNumbers) {
                jdbc.update(
                        "DELETE FROM nv_provider_callback_log WHERE transaction_no = ?",
                        transactionNo);
                jdbc.update(
                        "DELETE FROM nv_payment_sub_transaction WHERE transaction_no = ?",
                        transactionNo);
            }
            jdbc.update(
                    "DELETE FROM nv_withdrawal_recipient_change_log WHERE withdrawal_id = ?",
                    withdrawalId);
            jdbc.update(
                    "DELETE FROM nv_payment_transaction WHERE type = 'WITHDRAWAL' AND ref_id = ?",
                    withdrawalId);
            jdbc.update("DELETE FROM nv_withdrawal WHERE id = ?", withdrawalId);
        }
        if (customerId != null) {
            jdbc.update("DELETE FROM nv_customer_ledger WHERE customer_id = ?", customerId);
            jdbc.update("DELETE FROM nv_customer WHERE id = ?", customerId);
        }
        if (paymentBankId != null) {
            jdbc.update(
                    "DELETE FROM nv_payment_provider_bank_code WHERE payment_bank_id = ?",
                    paymentBankId);
            jdbc.update("DELETE FROM nv_payment_bank WHERE id = ?", paymentBankId);
        }
        if (replacementPaymentBankId != null) {
            jdbc.update(
                    "DELETE FROM nv_payment_provider_bank_code WHERE payment_bank_id = ?",
                    replacementPaymentBankId);
            jdbc.update(
                    "DELETE FROM nv_payment_bank WHERE id = ?",
                    replacementPaymentBankId);
        }
        if (paymentChannelId != null) {
            jdbc.update("DELETE FROM nv_payment_channel WHERE id = ?", paymentChannelId);
        }
    }

    @Test
    @Timeout(60)
    void concurrentStartsCreateExactlyOneActiveTransferAttempt() throws Exception {
        TransferCase transferCase = insertApprovedWithdrawal();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(() -> startAttempt(
                    transferCase, ready, start));
            Future<Boolean> second = executor.submit(() -> startAttempt(
                    transferCase, ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(List.of(
                    first.get(30, TimeUnit.SECONDS),
                    second.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            executor.shutdownNow();
        }

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL'
                   AND operation = 'TRANSFER'
                   AND ref_id = ?
                   AND status = 'IN_PROGRESS'
                """, Long.class, withdrawalId)).isEqualTo(1L);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                WithdrawalStatus.class,
                withdrawalId)).isEqualTo(WithdrawalStatus.TRANSFER_INITIATING);
    }

    @Test
    void providerAndPaymentRoutersRejectCallerOwnedTransactions() {
        assertThatThrownBy(() -> transactions.executeWithoutResult(
                ignored -> initiationExecutor.retry(Long.MAX_VALUE)))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> transactions.executeWithoutResult(
                ignored -> paymentResults.apply(null)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void repeatedStartWithAnActiveAttemptUsesTheSharedStateChangedResult() {
        TransferCase transferCase = insertApprovedWithdrawal();
        transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());

        assertThatThrownBy(() -> transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId()))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal state has changed.");

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL'
                   AND ref_id = ?
                   AND status = 'IN_PROGRESS'
                """, Long.class, withdrawalId)).isEqualTo(1L);
    }

    @Test
    void uncertainRetryReusesTheAttemptAndItsFrozenSnapshot() {
        TransferCase transferCase = insertApprovedWithdrawal();
        jdbc.update("UPDATE nv_payment_channel SET collection_channel_code='COLLECT-OLD', transfer_channel_code='TRANSFER-OLD' WHERE id=?",
                transferCase.getPaymentChannelId());
        WithdrawalTransferService.AttemptHandle first = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        jdbc.update("UPDATE nv_payment_channel SET collection_channel_code='COLLECT-NEW', transfer_channel_code='TRANSFER-NEW' WHERE id=?",
                transferCase.getPaymentChannelId());
        // Model an attempt created before a Provider gateway address changed.
        jdbc.update("UPDATE nv_payment_transaction SET endpoint=? WHERE transaction_no=?",
                "https://historical.provider.test/transfer", first.getTransactionNo());
        transfers.recordUncertain(
                first,
                "timeout account=1234567890 secret=provider-secret");
        String frozenBankCode = jdbc.queryForObject("""
                SELECT provider_bank_code
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, String.class, first.getTransactionNo());
        String frozenBankName = jdbc.queryForObject("SELECT bank_name FROM nv_withdrawal WHERE id=?",
                String.class, withdrawalId);
        jdbc.update("UPDATE nv_payment_bank SET name='Changed bank display name' WHERE id=?", paymentBankId);
        jdbc.update("""
                UPDATE nv_payment_provider_bank_code
                   SET bank_code = ?
                 WHERE payment_bank_id = ? AND provider = 'nekpay'
                """, "CHANGED-BANK-CODE", paymentBankId);
        jdbc.update("""
                UPDATE nv_payment_channel
                   SET transfer_secret = 'changed-secret'
                 WHERE id = ?
                """, paymentChannelId);

        WithdrawalTransferService.AttemptHandle resumed =
                transfers.resumeAttempt(withdrawalId);
        WithdrawalTransferService.PreparedTransfer prepared =
                transfers.prepareInvocation(resumed);

        assertThat(prepared.getRequest().getConfig().getProviderChannelCode()).isEqualTo("TRANSFER-OLD");
        assertThat(resumed.getTransactionNo()).isEqualTo(first.getTransactionNo());
        assertThat(prepared.getRequest().getTransactionNo())
                .isEqualTo(first.getTransactionNo());
        assertThat(prepared.getRequest().getConfig().getEndpoint())
                .hasToString("https://historical.provider.test/transfer");
        assertThat(prepared.getRequest().getRecipient().getProviderBankCode())
                .isEqualTo(frozenBankCode)
                .isNotEqualTo("CHANGED-BANK-CODE");
        assertThat(prepared.getRequest().getRecipient().getBankName()).isEqualTo(frozenBankName);
        assertThat(jdbc.queryForObject("""
                SELECT error_msg
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, String.class, first.getTransactionNo()))
                .contains("account=[REDACTED]")
                .contains("secret=[REDACTED]")
                .doesNotContain("1234567890")
                .doesNotContain("provider-secret");
    }

    @Test
    void acceptedInitiationMovesTheWithdrawalToTransferringOnce() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordUncertain(handle, "temporary timeout");

        transfers.recordAccepted(
                handle, new TransferInitiationResult("PROVIDER-ISSUE-47"));
        transfers.recordAccepted(
                handle, new TransferInitiationResult("PROVIDER-ISSUE-47"));

        assertThat(jdbc.queryForMap("""
                SELECT status, provider_transaction_no, error_msg
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, handle.getTransactionNo()))
                .containsEntry("status", "IN_PROGRESS")
                .containsEntry(
                        "provider_transaction_no", "PROVIDER-ISSUE-47")
                .containsEntry("error_msg", null);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFERRING");
    }

    @Test
    void rejectedInitiationEndsTheAttemptAndPermitsASequentialAttempt() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle rejected =
                transfers.createAttempt(
                        transferCase.getWithdrawalId(),
                        transferCase.getPaymentChannelId());

        transfers.recordRejected(rejected, "Provider rejected the transfer");
        WithdrawalTransferService.AttemptHandle next = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());

        assertThat(next.getTransactionNo()).isNotEqualTo(rejected.getTransactionNo());
        assertThat(jdbc.queryForList("""
                SELECT status
                  FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                 ORDER BY id
                """, String.class, withdrawalId))
                .containsExactly("FAILED", "IN_PROGRESS");
        assertThat(jdbc.queryForObject("""
                SELECT error_msg FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, String.class, rejected.getTransactionNo()))
                .isEqualTo("Provider rejected the transfer");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFER_INITIATING");
    }

    @Test
    void definitelyNotSentEndsTheInitialAttempt() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());

        transfers.recordDefinitelyNotSent(handle, "Request was not sent");

        assertThat(jdbc.queryForObject("""
                SELECT status FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, String.class, handle.getTransactionNo()))
                .isEqualTo("FAILED");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFER_RETRY_PENDING");
    }

    @Test
    void invalidChannelRoutingLeavesTheWithdrawalAndAttemptsUnchanged() {
        TransferCase transferCase = insertApprovedWithdrawal();
        jdbc.update(
                "DELETE FROM nv_payment_provider_bank_code WHERE payment_bank_id = ?",
                paymentBankId);

        assertThatThrownBy(() -> transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId()))
                .isInstanceOf(IllegalConditionException.class);

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                """, Long.class, withdrawalId)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("APPROVED");
    }

    @Test
    void attemptCreationRollsBackWhenTheWithdrawalTransitionFails() {
        TransferCase transferCase = insertApprovedWithdrawal();
        jdbc.execute("""
                CREATE TRIGGER issue47_reject_attempt_transition
                BEFORE UPDATE ON nv_withdrawal
                FOR EACH ROW
                BEGIN
                    IF NEW.status = 'TRANSFER_INITIATING' THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'forced attempt transition failure';
                    END IF;
                END
                """);
        try {
            assertThatThrownBy(() -> transfers.createAttempt(
                    transferCase.getWithdrawalId(),
                    transferCase.getPaymentChannelId()))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER issue47_reject_attempt_transition");
        }

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                """, Long.class, withdrawalId)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("APPROVED");
    }

    @Test
    void transferAcknowledgementIsAppliedOnceAndRepeatedAsOrdinarySuccess() {
        TransferCase transferCase = insertApprovedWithdrawal();
        transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());

        transfers.acknowledge(transferCase.getWithdrawalId());
        transfers.acknowledge(transferCase.getWithdrawalId());

        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFERRING");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL'
                   AND ref_id = ?
                   AND status = 'IN_PROGRESS'
                """, Long.class, withdrawalId)).isEqualTo(1L);
    }

    @Test
    void terminationReleasesTheHoldOnceAndKeepsTheFirstReason() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");

        transfers.terminate(withdrawalId, "Stop after verified failures");
        transfers.terminate(withdrawalId, "Stop after verified failures");

        assertThat(jdbc.queryForObject("""
                SELECT balance FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("1000.000000");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_customer_ledger
                 WHERE customer_id = ?
                   AND type = 'WITHDRAWAL_RELEASE'
                   AND ref = ?
                """, Long.class, customerId, withdrawalId.toString()))
                .isEqualTo(1L);
        assertThat(jdbc.queryForMap("""
                SELECT status, termination_reason
                  FROM nv_withdrawal WHERE id = ?
                """, withdrawalId))
                .containsEntry("status", "TRANSFER_FAILED")
                .containsEntry(
                        "termination_reason", "Stop after verified failures");

        assertThatThrownBy(() -> transfers.terminate(
                withdrawalId, "A different later reason"))
                .isInstanceOf(IllegalConditionException.class);
        assertThat(jdbc.queryForObject("""
                SELECT termination_reason FROM nv_withdrawal WHERE id = ?
                """, String.class, withdrawalId))
                .isEqualTo("Stop after verified failures");
    }

    @Test
    void everyAcceptedRecipientChangeAppendsEvidenceIncludingEqualValues() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");
        Long replacementBankId = insertReplacementBank();

        transfers.replaceRecipient(
                withdrawalId,
                replacementBankId,
                "Replacement Holder",
                "2000000047", "234", "8012345678",
                "Use the verified recipient",
                77L);
        transfers.replaceRecipient(
                withdrawalId,
                replacementBankId,
                "Replacement Holder",
                "2000000047", "234", "8012345678",
                "Repeat the accepted request",
                77L);

        assertThat(jdbc.queryForMap("""
                SELECT payment_bank_id, bank_name, account_holder, account_number
                  FROM nv_withdrawal WHERE id = ?
                """, withdrawalId))
                .containsEntry("payment_bank_id", replacementBankId)
                .containsEntry("bank_name", "Issue 47 Replacement Bank")
                .containsEntry("account_holder", "Replacement Holder")
                .containsEntry("account_number", "2000000047");
        assertThat(jdbc.queryForList("""
                SELECT before_payment_bank_id, after_payment_bank_id, reason
                  FROM nv_withdrawal_recipient_change_log
                 WHERE withdrawal_id = ?
                 ORDER BY id
                """, withdrawalId))
                .hasSize(2)
                .satisfiesExactly(
                        first -> {
                            assertThat(first)
                                    .containsEntry(
                                            "before_payment_bank_id", paymentBankId)
                                    .containsEntry(
                                            "after_payment_bank_id", replacementBankId)
                                    .containsEntry(
                                            "reason", "Use the verified recipient");
                        },
                        second -> {
                            assertThat(second)
                                    .containsEntry(
                                            "before_payment_bank_id", replacementBankId)
                                    .containsEntry(
                                            "after_payment_bank_id", replacementBankId)
                                    .containsEntry(
                                            "reason", "Repeat the accepted request");
                        });
    }

    @Test
    void unsupportedBankCannotReplaceAnApprovedWithdrawalsRecipient() {
        insertApprovedWithdrawal();
        Long replacementBankId = insertReplacementBank();
        jdbc.update("DELETE FROM nv_payment_provider_bank_code WHERE payment_bank_id = ?", replacementBankId);
        assertThatThrownBy(() -> transfers.replaceRecipient(
                withdrawalId, replacementBankId, "New Holder", "NEWACCOUNT", "234", "8098765432",
                "Replace recipient", 1L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The selected bank currently does not support withdrawals. Select another bank.");
        assertThat(jdbc.queryForObject("SELECT payment_bank_id FROM nv_withdrawal WHERE id = ?",
                Long.class, withdrawalId)).isEqualTo(paymentBankId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal_recipient_change_log WHERE withdrawal_id = ?",
                Integer.class, withdrawalId)).isZero();
    }

    @Test
    void approvedWithdrawalWithoutAnAttemptCanReplaceItsRecipient() {
        insertApprovedWithdrawal();
        Long replacementBankId = insertReplacementBank();

        transfers.replaceRecipient(
                withdrawalId,
                replacementBankId,
                "Replacement Holder",
                "2000000047", "234", "8012345678",
                "Correct before the first attempt",
                77L);

        assertThat(jdbc.queryForObject("""
                SELECT payment_bank_id FROM nv_withdrawal WHERE id = ?
                """, Long.class, withdrawalId)).isEqualTo(replacementBankId);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                """, Long.class, withdrawalId)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_withdrawal_recipient_change_log
                 WHERE withdrawal_id = ?
                """, Long.class, withdrawalId)).isEqualTo(1L);
    }

    @Test
    void activeAttemptPreventsRecipientReplacement() {
        TransferCase transferCase = insertApprovedWithdrawal();
        transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        Long replacementBankId = insertReplacementBank();

        assertThatThrownBy(() -> transfers.replaceRecipient(
                withdrawalId,
                replacementBankId,
                "Replacement Holder",
                "2000000047", "234", "8012345678",
                "Cannot change an active attempt",
                77L)).isInstanceOf(IllegalConditionException.class);

        assertThat(jdbc.queryForObject("""
                SELECT payment_bank_id FROM nv_withdrawal WHERE id = ?
                """, Long.class, withdrawalId)).isEqualTo(paymentBankId);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_withdrawal_recipient_change_log
                 WHERE withdrawal_id = ?
                """, Long.class, withdrawalId)).isZero();
    }

    @Test
    void successfulFinalOutcomeAppliesAllFinancialFactsOnce() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordAccepted(
                handle, new TransferInitiationResult("PROVIDER-ORDER-47"));
        VerifiedPaymentSubTransaction outcome = providerOutcome(
                handle,
                "PROVIDER-ORDER-47",
                "PROVIDER-PAYMENT-47",
                PaymentSubTransactionOutcome.SUCCEEDED);

        PaymentSubTransactionResult first =
                transfers.applyProviderOutcome(outcome);
        PaymentSubTransactionResult repeated =
                transfers.applyProviderOutcome(outcome);

        assertThat(first.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(repeated.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        assertThat(repeated.getSubTransactionId())
                .isEqualTo(first.getSubTransactionId());
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_sub_transaction
                 WHERE transaction_no = ?
                """, Long.class, handle.getTransactionNo())).isEqualTo(1L);
        assertThat(jdbc.queryForMap("""
                SELECT status, completion_source, completion_admin_id,
                       completion_reason
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, handle.getTransactionNo()))
                .containsEntry("status", "COMPLETED")
                .containsEntry("completion_source", "PROVIDER")
                .containsEntry("completion_admin_id", null)
                .containsEntry("completion_reason", null);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("PAID");
        assertThat(jdbc.queryForObject("""
                SELECT withdraw_total FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("1000.000000");
    }

    @Test
    void conflictingFinalFactsPreserveTheFirstAcceptedOutcome() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        VerifiedPaymentSubTransaction accepted = providerOutcome(
                handle,
                "PROVIDER-ORDER-47",
                "PROVIDER-PAYMENT-47",
                PaymentSubTransactionOutcome.SUCCEEDED);
        transfers.applyProviderOutcome(accepted);

        List<VerifiedPaymentSubTransaction> conflicts = List.of(
                providerOutcome(
                        handle,
                        "DIFFERENT-PROVIDER-ORDER",
                        "PROVIDER-PAYMENT-47",
                        PaymentSubTransactionOutcome.SUCCEEDED),
                providerOutcome(
                        handle,
                        "PROVIDER-ORDER-47",
                        "DIFFERENT-PAYMENT",
                        PaymentSubTransactionOutcome.SUCCEEDED),
                providerOutcome(
                        handle,
                        "PROVIDER-ORDER-47",
                        "PROVIDER-PAYMENT-47",
                        PaymentSubTransactionOutcome.FAILED),
                providerOutcome(
                        handle,
                        "PROVIDER-ORDER-47",
                        "PROVIDER-PAYMENT-47",
                        PaymentSubTransactionOutcome.SUCCEEDED,
                        "899.000000"));

        for (VerifiedPaymentSubTransaction conflict : conflicts) {
            assertThat(transfers.applyProviderOutcome(conflict).getStatus())
                    .isEqualTo(PaymentSubTransactionStatus.CONFLICT);
        }
        assertThat(jdbc.queryForMap("""
                SELECT outcome, payment_no, amount
                  FROM nv_payment_sub_transaction
                 WHERE transaction_no = ?
                """, handle.getTransactionNo()))
                .containsEntry("outcome", "SUCCEEDED")
                .containsEntry("payment_no", "PROVIDER-PAYMENT-47")
                .containsEntry(
                        "amount", new java.math.BigDecimal("900.000000"));
        assertThat(jdbc.queryForObject("""
                SELECT provider_transaction_no
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, String.class, handle.getTransactionNo()))
                .isEqualTo("PROVIDER-ORDER-47");
        assertThat(jdbc.queryForObject("""
                SELECT withdraw_total FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("1000.000000");
    }

    @Test
    void adminFinalOutcomeIsIdempotentAndProviderConfirmationKeepsItsAudit() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());

        PaymentSubTransactionResult first = transfers.reconcileOutcome(
                withdrawalId,
                PaymentSubTransactionOutcome.SUCCEEDED,
                77L,
                "Verified in the Provider portal");
        PaymentSubTransactionResult repeated = transfers.reconcileOutcome(
                withdrawalId,
                PaymentSubTransactionOutcome.SUCCEEDED,
                77L,
                "Verified in the Provider portal");
        PaymentSubTransactionResult providerConfirmation =
                transfers.applyProviderOutcome(providerOutcome(
                        handle,
                        "PROVIDER-ORDER-47",
                        "PROVIDER-PAYMENT-47",
                        PaymentSubTransactionOutcome.SUCCEEDED));

        assertThat(first.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(repeated.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        assertThat(providerConfirmation.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.DUPLICATE);
        assertThat(jdbc.queryForMap("""
                SELECT provider_transaction_no, completion_source,
                       completion_admin_id, completion_reason
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, handle.getTransactionNo()))
                .containsEntry(
                        "provider_transaction_no", "PROVIDER-ORDER-47")
                .containsEntry("completion_source", "ADMIN")
                .containsEntry("completion_admin_id", 77L)
                .containsEntry(
                        "completion_reason", "Verified in the Provider portal");
        assertThat(jdbc.queryForMap("""
                SELECT payment_no, outcome
                  FROM nv_payment_sub_transaction
                 WHERE transaction_no = ?
                """, handle.getTransactionNo()))
                .containsEntry("payment_no", null)
                .containsEntry("outcome", "SUCCEEDED");
        assertThat(jdbc.queryForObject("""
                SELECT withdraw_total FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("1000.000000");
    }

    @Test
    void failedFinalOutcomeKeepsTheHoldAndPermitsTheNextAttempt() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle failed = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());

        PaymentSubTransactionResult result = transfers.applyProviderOutcome(
                providerOutcome(
                        failed,
                        "PROVIDER-ORDER-FAILED",
                        "PROVIDER-PAYMENT-FAILED",
                        PaymentSubTransactionOutcome.FAILED));
        WithdrawalTransferService.AttemptHandle next = transfers.createAttempt(
                withdrawalId, paymentChannelId);

        assertThat(result.getStatus())
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(next.getTransactionNo()).isNotEqualTo(failed.getTransactionNo());
        assertThat(jdbc.queryForList("""
                SELECT status FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                 ORDER BY id
                """, String.class, withdrawalId))
                .containsExactly("FAILED", "IN_PROGRESS");
        assertThat(jdbc.queryForObject("""
                SELECT balance FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("0.000000");
        assertThat(jdbc.queryForObject("""
                SELECT withdraw_total FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("0.000000");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_customer_ledger
                 WHERE customer_id = ? AND type = 'WITHDRAWAL_RELEASE'
                """, Long.class, customerId)).isZero();
    }

    @Test
    void lateAcceptedResultCannotMoveAFinalWithdrawalBackward() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.applyProviderOutcome(providerOutcome(
                handle,
                "PROVIDER-ORDER-47",
                "PROVIDER-PAYMENT-47",
                PaymentSubTransactionOutcome.SUCCEEDED));

        transfers.recordAccepted(
                handle, new TransferInitiationResult("PROVIDER-ORDER-47"));
        assertThatThrownBy(() -> transfers.recordAccepted(
                handle, new TransferInitiationResult("DIFFERENT-PROVIDER-ORDER")))
                .isInstanceOf(InvalidArgumentException.class);

        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("PAID");
        assertThat(jdbc.queryForObject("""
                SELECT status FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, String.class, handle.getTransactionNo()))
                .isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_sub_transaction
                 WHERE transaction_no = ?
                """, Long.class, handle.getTransactionNo())).isEqualTo(1L);
        assertThat(jdbc.queryForObject("""
                SELECT withdraw_total FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("1000.000000");
    }

    @Test
    void laterSuccessWriteFailureRollsBackTheWholeFinalOutcome() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        jdbc.execute("""
                CREATE TRIGGER issue47_reject_withdraw_total
                BEFORE UPDATE ON nv_customer
                FOR EACH ROW
                BEGIN
                    IF NEW.withdraw_total > OLD.withdraw_total THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'forced withdraw total failure';
                    END IF;
                END
                """);
        try {
            assertThatThrownBy(() -> transfers.applyProviderOutcome(
                    providerOutcome(
                            handle,
                            "PROVIDER-ORDER-47",
                            "PROVIDER-PAYMENT-47",
                            PaymentSubTransactionOutcome.SUCCEEDED)))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER issue47_reject_withdraw_total");
        }

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_sub_transaction
                 WHERE transaction_no = ?
                """, Long.class, handle.getTransactionNo())).isZero();
        assertThat(jdbc.queryForMap("""
                SELECT status, provider_transaction_no, completion_source
                  FROM nv_payment_transaction
                 WHERE transaction_no = ?
                """, handle.getTransactionNo()))
                .containsEntry("status", "IN_PROGRESS")
                .containsEntry("provider_transaction_no", null)
                .containsEntry("completion_source", null);
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFER_INITIATING");
        assertThat(jdbc.queryForObject("""
                SELECT withdraw_total FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("0.000000");
    }

    @Test
    void terminationFailureRollsBackTheBalanceReleaseAndLedgerEvidence() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");
        jdbc.execute("""
                CREATE TRIGGER issue47_reject_termination
                BEFORE UPDATE ON nv_withdrawal
                FOR EACH ROW
                BEGIN
                    IF NEW.status = 'TRANSFER_FAILED' THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'forced termination failure';
                    END IF;
                END
                """);
        try {
            assertThatThrownBy(() -> transfers.terminate(
                    withdrawalId, "Stop after verified failures"))
                    .isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER issue47_reject_termination");
        }

        assertThat(jdbc.queryForObject("""
                SELECT balance FROM nv_customer WHERE id = ?
                """, java.math.BigDecimal.class, customerId))
                .isEqualByComparingTo("0.000000");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_customer_ledger
                 WHERE customer_id = ? AND type = 'WITHDRAWAL_RELEASE'
                """, Long.class, customerId)).isZero();
        assertThat(jdbc.queryForMap("""
                SELECT status, termination_reason
                  FROM nv_withdrawal WHERE id = ?
                """, withdrawalId))
                .containsEntry("status", "TRANSFER_RETRY_PENDING")
                .containsEntry("termination_reason", null);
    }

    @Test
    void recipientEvidenceFailureRollsBackTheRecipientUpdate() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");
        Long replacementBankId = insertReplacementBank();
        jdbc.execute("""
                CREATE TRIGGER issue47_reject_recipient_log
                BEFORE INSERT ON nv_withdrawal_recipient_change_log
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'forced recipient log failure'
                """);
        try {
            assertThatThrownBy(() -> transfers.replaceRecipient(
                    withdrawalId,
                    replacementBankId,
                    "Replacement Holder",
                    "2000000047", "234", "8012345678",
                    "Use the verified recipient",
                    77L)).isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER issue47_reject_recipient_log");
        }

        assertThat(jdbc.queryForMap("""
                SELECT payment_bank_id, bank_name, account_holder, account_number
                  FROM nv_withdrawal WHERE id = ?
                """, withdrawalId))
                .containsEntry("payment_bank_id", paymentBankId)
                .containsEntry("bank_name", "Issue 47 Bank")
                .containsEntry("account_holder", "Issue 47 Customer")
                .containsEntry("account_number", "1000000047");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_withdrawal_recipient_change_log
                 WHERE withdrawal_id = ?
                """, Long.class, withdrawalId)).isZero();
    }

    @Test
    void recipientUpdateFailureDoesNotAppendEvidence() {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");
        Long replacementBankId = insertReplacementBank();
        jdbc.execute("""
                CREATE TRIGGER issue47_reject_recipient_update
                BEFORE UPDATE ON nv_withdrawal
                FOR EACH ROW
                BEGIN
                    IF NEW.account_number = '2000000047' THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'forced recipient update failure';
                    END IF;
                END
                """);
        try {
            assertThatThrownBy(() -> transfers.replaceRecipient(
                    withdrawalId,
                    replacementBankId,
                    "Replacement Holder",
                    "2000000047", "234", "8012345678",
                    "Use the verified recipient",
                    77L)).isInstanceOf(RuntimeException.class);
        } finally {
            jdbc.execute("DROP TRIGGER issue47_reject_recipient_update");
        }

        assertThat(jdbc.queryForObject("""
                SELECT account_number FROM nv_withdrawal WHERE id = ?
                """, String.class, withdrawalId)).isEqualTo("1000000047");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_withdrawal_recipient_change_log
                 WHERE withdrawal_id = ?
                """, Long.class, withdrawalId)).isZero();
    }

    @Test
    @Timeout(60)
    void synchronousAcceptanceAndFinalCallbackUseOneCompatibleLockOrder()
            throws Exception {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> synchronous = executor.submit(() -> {
                ready.countDown();
                await(start);
                transfers.recordAccepted(
                        handle,
                        new TransferInitiationResult("PROVIDER-ORDER-47"));
            });
            Future<PaymentSubTransactionResult> callback = executor.submit(() -> {
                ready.countDown();
                await(start);
                return transfers.applyProviderOutcome(providerOutcome(
                        handle,
                        "PROVIDER-ORDER-47",
                        "PROVIDER-PAYMENT-47",
                        PaymentSubTransactionOutcome.SUCCEEDED));
            });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            synchronous.get(30, TimeUnit.SECONDS);
            assertThat(callback.get(30, TimeUnit.SECONDS).getStatus())
                    .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        } finally {
            executor.shutdownNow();
        }

        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("PAID");
    }

    @Test
    @Timeout(60)
    void terminationAndLateCallbackCompleteWithoutALockCycle()
            throws Exception {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> termination = executor.submit(() -> {
                ready.countDown();
                await(start);
                transfers.terminate(
                        withdrawalId, "Stop after verified failures");
            });
            Future<PaymentSubTransactionResult> callback = executor.submit(() -> {
                ready.countDown();
                await(start);
                return transfers.applyProviderOutcome(providerOutcome(
                        handle,
                        "PROVIDER-ORDER-LATE",
                        "PROVIDER-PAYMENT-LATE",
                        PaymentSubTransactionOutcome.FAILED));
            });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            termination.get(30, TimeUnit.SECONDS);
            assertThat(callback.get(30, TimeUnit.SECONDS).getStatus())
                    .isEqualTo(PaymentSubTransactionStatus.CONFLICT);
        } finally {
            executor.shutdownNow();
        }

        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFER_FAILED");
    }

    @Test
    @Timeout(60)
    void retryPendingRecipientChangeAndLateCallbackCompleteWithoutALockCycle()
            throws Exception {
        TransferCase transferCase = insertApprovedWithdrawal();
        WithdrawalTransferService.AttemptHandle handle = transfers.createAttempt(
                transferCase.getWithdrawalId(),
                transferCase.getPaymentChannelId());
        transfers.recordRejected(handle, "Provider rejected the transfer");
        Long replacementBankId = insertReplacementBank();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> recipientChange = executor.submit(() -> {
                ready.countDown();
                await(start);
                transfers.replaceRecipient(
                        withdrawalId,
                        replacementBankId,
                        "Replacement Holder",
                        "2000000047", "234", "8012345678",
                        "Use the verified recipient",
                        77L);
            });
            Future<PaymentSubTransactionResult> callback = executor.submit(() -> {
                ready.countDown();
                await(start);
                return transfers.applyProviderOutcome(providerOutcome(
                        handle,
                        "PROVIDER-ORDER-LATE",
                        "PROVIDER-PAYMENT-LATE",
                        PaymentSubTransactionOutcome.FAILED));
            });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            recipientChange.get(30, TimeUnit.SECONDS);
            assertThat(callback.get(30, TimeUnit.SECONDS).getStatus())
                    .isEqualTo(PaymentSubTransactionStatus.CONFLICT);
        } finally {
            executor.shutdownNow();
        }

        assertThat(jdbc.queryForObject("""
                SELECT payment_bank_id FROM nv_withdrawal WHERE id = ?
                """, Long.class, withdrawalId)).isEqualTo(replacementBankId);
    }

    private boolean startAttempt(
            TransferCase transferCase,
            CountDownLatch ready,
            CountDownLatch start) {
        ready.countDown();
        await(start);
        try {
            transfers.createAttempt(
                    transferCase.getWithdrawalId(),
                    transferCase.getPaymentChannelId());
            return true;
        } catch (IllegalConditionException exception) {
            return false;
        }
    }

    @Test
    void kakaPayRequiresARealPhoneBeforeCreatingAnAttemptAndUsesTheRecipientSnapshotOnRetry() {
        insertApprovedWithdrawal();
        jdbc.update("UPDATE nv_payment_channel SET provider = 'kakapay', collection_channel_code = '15002', transfer_channel_code = '15003' WHERE id = ?", paymentChannelId);
        jdbc.update("UPDATE nv_payment_provider_bank_code SET provider = 'kakapay', bank_code = '044' WHERE payment_bank_id = ?", paymentBankId);

        assertThatThrownBy(() -> transfers.createAttempt(withdrawalId, paymentChannelId))
                .isInstanceOf(com.gnilc.common.exception.InvalidArgumentException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_transaction WHERE type = 'WITHDRAWAL' AND ref_id = ?",
                Integer.class, withdrawalId)).isZero();
        transfers.replaceRecipient(withdrawalId, paymentBankId, "Verified Holder", "1000000047",
                "234", "8098765432", "Confirm real recipient phone", 77L);
        var handle = transfers.createAttempt(withdrawalId, paymentChannelId);
        jdbc.update("UPDATE nv_customer SET phone = '8000000000' WHERE id = ?", customerId);

        var prepared = transfers.prepareInvocation(transfers.resumeAttempt(withdrawalId));
        assertThat(prepared.getRequest().getTransactionNo()).isEqualTo(handle.getTransactionNo());
        assertThat(prepared.getRequest().getRecipient().getDialCode()).isEqualTo("234");
        assertThat(prepared.getRequest().getRecipient().getPhone()).isEqualTo("8098765432");
        assertThatThrownBy(() -> transfers.replaceRecipient(withdrawalId, paymentBankId, "Changed Holder", "1000000047",
                "234", "8000000001", "Cannot change an active attempt", 77L))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class);
    }

    private TransferCase insertApprovedWithdrawal() {
        long sequence = CASE_SEQUENCE.incrementAndGet();
        long userId = 9_470_000_000L + sequence;
        String phone = String.format("80547%06d", sequence);
        String invitationCode = String.format("%06d", sequence);
        jdbc.update("""
                INSERT INTO nv_customer (
                    del, create_time, user_id, dial_code, phone, password,
                    nickname, status, balance, withdraw_total,
                    invitation_code, reg_ip
                ) VALUES (
                    0, UTC_TIMESTAMP(6), ?, '234', ?, 'hash',
                    'Issue 47 Customer', 1, 0.000000, 0.000000, ?, '127.0.0.1'
                )
                """, userId, phone, invitationCode);
        customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE user_id = ?", Long.class, userId);

        String bankSymbol = "ISSUE47BANK" + sequence;
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    del, create_time, name, symbol, enabled
                ) VALUES (0, UTC_TIMESTAMP(6), 'Issue 47 Bank', ?, 1)
                """, bankSymbol);
        paymentBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = ?",
                Long.class,
                bankSymbol);
        jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, payment_bank_id, provider, bank_code
                ) VALUES (UTC_TIMESTAMP(6), ?, 'nekpay', ?)
                """, paymentBankId, "BANK-" + sequence);

        String providerChannelCode = "CHANNEL-" + sequence;
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, priority, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Issue 47 Channel', 'nekpay', ?, ?, 'merchant', 'collection-secret', 'transfer-secret', 0, 1
                )
                """, providerChannelCode, providerChannelCode);
        paymentChannelId = jdbc.queryForObject("""
                SELECT id FROM nv_payment_channel
                 WHERE provider = 'nekpay' AND collection_channel_code = ?
                """, Long.class, providerChannelCode);

        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, payment_bank_id,
                    account_holder, account_number, bank_name,
                    amount, fee, net_amount, status, review_time
                ) VALUES (
                    UTC_TIMESTAMP(6), ?, ?, 'Issue 47 Customer', '1000000047',
                    'Issue 47 Bank', 1000.000000, 100.000000, 900.000000,
                    'APPROVED', UTC_TIMESTAMP(6)
                )
                """, customerId, paymentBankId);
        withdrawalId = jdbc.queryForObject("""
                SELECT id FROM nv_withdrawal
                 WHERE customer_id = ?
                 ORDER BY id DESC LIMIT 1
                """, Long.class, customerId);
        return new TransferCase(withdrawalId, paymentChannelId);
    }

    private Long insertReplacementBank() {
        long sequence = CASE_SEQUENCE.incrementAndGet();
        String symbol = "ISSUE47REPLACEMENT" + sequence;
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    del, create_time, name, symbol, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Issue 47 Replacement Bank', ?, 1
                )
                """, symbol);
        replacementPaymentBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = ?",
                Long.class,
                symbol);
        jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code
                    (create_time, payment_bank_id, provider, bank_code)
                VALUES (UTC_TIMESTAMP(6), ?, 'nekpay', ?)
                """, replacementPaymentBankId, "REPLACEMENT-" + sequence);
        return replacementPaymentBankId;
    }

    private VerifiedPaymentSubTransaction providerOutcome(
            WithdrawalTransferService.AttemptHandle handle,
            String providerTransactionNo,
            String paymentNo,
            PaymentSubTransactionOutcome outcome) {
        return providerOutcome(
                handle,
                providerTransactionNo,
                paymentNo,
                outcome,
                "900.000000");
    }

    private VerifiedPaymentSubTransaction providerOutcome(
            WithdrawalTransferService.AttemptHandle handle,
            String providerTransactionNo,
            String paymentNo,
            PaymentSubTransactionOutcome outcome,
            String amount) {
        return new VerifiedPaymentSubTransaction(
                PaymentOperation.TRANSFER,
                handle.getTransactionNo(),
                null,
                outcome,
                providerTransactionNo,
                paymentNo,
                new java.math.BigDecimal(amount),
                PaymentCompletionSource.PROVIDER,
                null,
                null);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for concurrent start");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for concurrent start", exception);
        }
    }

    @Value
    private static class TransferCase {
        Long withdrawalId;
        Long paymentChannelId;
    }
}
