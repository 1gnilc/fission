package com.gnilc.fission.withdrawal;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WithdrawalTransferStateRulesTest {
    @Test
    void acceptsASequenceOfFailedAttemptsFollowedByOneActiveAttempt() {
        assertThatNoException().isThrownBy(() ->
                WithdrawalTransferStateRules.requireValid(
                        7L,
                        WithdrawalStatus.TRANSFER_INITIATING,
                        null,
                        List.of(
                                attempt(12L, PaymentTransactionStatus.IN_PROGRESS),
                                attempt(11L, PaymentTransactionStatus.FAILED))));
    }

    @Test
    void rejectsMultipleActiveAttempts() {
        assertThatThrownBy(() -> WithdrawalTransferStateRules.requireValid(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                null,
                List.of(
                        attempt(12L, PaymentTransactionStatus.IN_PROGRESS),
                        attempt(11L, PaymentTransactionStatus.IN_PROGRESS))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Withdrawal Transfer state is inconsistent");
    }

    @Test
    void retryPendingRequiresTheLatestAttemptToBeFailed() {
        assertThatThrownBy(() -> WithdrawalTransferStateRules.requireValid(
                7L,
                WithdrawalStatus.TRANSFER_RETRY_PENDING,
                null,
                List.of(attempt(12L, PaymentTransactionStatus.COMPLETED))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void paidRequiresExactlyOneCompletedAttemptAndNoActiveAttempt() {
        assertThatNoException().isThrownBy(() ->
                WithdrawalTransferStateRules.requireValid(
                        7L,
                        WithdrawalStatus.PAID,
                        null,
                        List.of(
                                attempt(12L, PaymentTransactionStatus.COMPLETED),
                                attempt(11L, PaymentTransactionStatus.FAILED))));

        assertThatThrownBy(() -> WithdrawalTransferStateRules.requireValid(
                7L,
                WithdrawalStatus.PAID,
                null,
                List.of(
                        attempt(13L, PaymentTransactionStatus.COMPLETED),
                        attempt(12L, PaymentTransactionStatus.COMPLETED))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void finalFailureRequiresAReasonAndFailedLatestAttempt() {
        assertThatThrownBy(() -> WithdrawalTransferStateRules.requireValid(
                7L,
                WithdrawalStatus.TRANSFER_FAILED,
                null,
                List.of(attempt(12L, PaymentTransactionStatus.FAILED))))
                .isInstanceOf(IllegalStateException.class);

        assertThatNoException().isThrownBy(() ->
                WithdrawalTransferStateRules.requireValid(
                        7L,
                        WithdrawalStatus.TRANSFER_FAILED,
                        "Stopped after reconciliation.",
                        List.of(attempt(12L, PaymentTransactionStatus.FAILED))));
    }

    private PaymentTransactionBo attempt(
            Long id, PaymentTransactionStatus status) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(id);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setRefId(7L);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setStatus(status);
        return transaction;
    }
}
