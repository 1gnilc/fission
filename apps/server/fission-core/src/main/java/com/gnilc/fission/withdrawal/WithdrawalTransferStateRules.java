package com.gnilc.fission.withdrawal;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class WithdrawalTransferStateRules {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            WithdrawalTransferStateRules.class);
    private static final String INCONSISTENT =
            "Withdrawal Transfer state is inconsistent";

    private WithdrawalTransferStateRules() {
    }

    public static void requireValid(
            Long withdrawalId,
            WithdrawalStatus withdrawalStatus,
            String terminationReason,
            List<PaymentTransactionBo> attempts) {
        List<PaymentTransactionBo> history = attempts == null
                ? List.of() : attempts;
        long inProgress = history.stream()
                .filter(attempt -> attempt.getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS)
                .count();
        long completed = history.stream()
                .filter(attempt -> attempt.getStatus()
                        == PaymentTransactionStatus.COMPLETED)
                .count();
        long failed = history.stream()
                .filter(attempt -> attempt.getStatus()
                        == PaymentTransactionStatus.FAILED)
                .count();
        PaymentTransactionStatus latest = history.isEmpty()
                ? null : history.get(0).getStatus();
        boolean attemptsValid = history.stream().allMatch(attempt ->
                attempt != null
                        && attempt.getType() == PaymentTransactionType.WITHDRAWAL
                        && attempt.getOperation() == PaymentOperation.TRANSFER
                        && withdrawalId != null
                        && withdrawalId.equals(attempt.getRefId())
                        && attempt.getStatus() != null)
                && inProgress + completed + failed == history.size();
        boolean reasonValid = withdrawalStatus == WithdrawalStatus.TRANSFER_FAILED
                ? StringUtils.isNotBlank(terminationReason)
                : terminationReason == null;
        boolean pairingValid = attemptsValid
                && reasonValid
                && validPairing(
                withdrawalStatus,
                history.size(),
                inProgress,
                completed,
                failed,
                latest);
        if (!pairingValid) {
            LOGGER.error(
                    "Withdrawal Transfer state defect: withdrawalId={}, withdrawalStatus={}, attempts={}, inProgress={}, completed={}, failed={}, latest={}",
                    withdrawalId,
                    withdrawalStatus,
                    history.size(),
                    inProgress,
                    completed,
                    failed,
                    latest);
            throw new IllegalStateException(INCONSISTENT);
        }
    }

    private static boolean validPairing(
            WithdrawalStatus status,
            int count,
            long inProgress,
            long completed,
            long failed,
            PaymentTransactionStatus latest) {
        if (status == null) {
            return false;
        }
        return switch (status) {
            case PENDING, APPROVED, REJECTED -> count == 0;
            case TRANSFER_INITIATING, TRANSFERRING ->
                    inProgress == 1
                            && completed == 0
                            && latest == PaymentTransactionStatus.IN_PROGRESS;
            case TRANSFER_RETRY_PENDING, TRANSFER_FAILED ->
                    inProgress == 0
                            && completed == 0
                            && failed > 0
                            && latest == PaymentTransactionStatus.FAILED;
            case PAID -> inProgress == 0
                    && completed == 1
                    && latest == PaymentTransactionStatus.COMPLETED;
        };
    }
}
