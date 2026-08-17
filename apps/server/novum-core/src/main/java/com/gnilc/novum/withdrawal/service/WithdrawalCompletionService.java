package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.payment.callback.CallbackProcessingResult;
import com.gnilc.novum.payment.callback.TransferCallback;
import com.gnilc.novum.payment.callback.TransferCallbackProcessor;
import com.gnilc.novum.payment.callback.TransferOutcome;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class WithdrawalCompletionService implements TransferCallbackProcessor {
    private final WithdrawalDao withdrawals;
    private final PaymentTransactionService transactions;
    private final CustomerService customers;
    private final WithdrawalReleaseService release;
    private final Clock clock;
    private final I18nMessageService messages;

    public WithdrawalCompletionService(
            WithdrawalDao withdrawals,
            PaymentTransactionService transactions,
            CustomerService customers,
            WithdrawalReleaseService release,
            Clock clock,
            I18nMessageService messages) {
        this.withdrawals = withdrawals;
        this.transactions = transactions;
        this.customers = customers;
        this.release = release;
        this.clock = clock;
        this.messages = messages;
    }

    @Override
    @Transactional
    public CallbackProcessingResult process(TransferCallback callback) {
        Preconditions.checkArgument(callback != null
                        && callback.outcome() != null
                        && callback.amount() != null,
                messages.get("system.withdrawal.transfer.callback.invalid"));
        TransferRecords records = getByTransactionNo(callback.transactionNo());
        Preconditions.checkArgument(callback.amount().compareTo(
                        records.transaction().getAmount()) == 0,
                messages.get("system.withdrawal.transfer.callback.invalid"));
        applyProviderTransactionNo(
                records.transaction(), callback.providerTransactionNo());
        return apply(records, callback.outcome(), PaymentCompletionSource.PROVIDER,
                null, null);
    }

    @Transactional
    public void confirmSucceeded(Long withdrawalId, Long adminId, String reason) {
        confirm(withdrawalId, adminId, reason, TransferOutcome.SUCCEEDED);
    }

    @Transactional
    public void confirmFailed(Long withdrawalId, Long adminId, String reason) {
        confirm(withdrawalId, adminId, reason, TransferOutcome.FAILED);
    }

    private void confirm(
            Long withdrawalId,
            Long adminId,
            String reason,
            TransferOutcome outcome) {
        validateReconciliation(withdrawalId, adminId, reason);
        PaymentTransactionBo transaction = transactions.getByReference(
                PaymentTransactionType.WITHDRAWAL, withdrawalId, true);
        WithdrawalBo withdrawal = transaction == null
                ? null
                : withdrawals.selectByIdForUpdate(withdrawalId);
        Preconditions.checkCondition(withdrawal != null
                        && withdrawal.getStatus() == WithdrawalStatus.TRANSFERRING
                        && transaction.getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS,
                messages.get("system.withdrawal.state.changed"));
        CallbackProcessingResult result = apply(
                new TransferRecords(withdrawal, transaction),
                outcome,
                PaymentCompletionSource.ADMIN,
                adminId,
                reason);
        Preconditions.checkCondition(result == CallbackProcessingResult.APPLIED,
                messages.get("system.withdrawal.state.changed"));
    }

    private CallbackProcessingResult apply(
            TransferRecords records,
            TransferOutcome outcome,
            PaymentCompletionSource source,
            Long adminId,
            String reason) {
        WithdrawalBo withdrawal = records.withdrawal();
        PaymentTransactionBo transaction = records.transaction();
        CallbackProcessingResult finalResult = finalResult(
                withdrawal, transaction, outcome);
        if (finalResult != null) {
            return finalResult;
        }
        if (withdrawal.getStatus() != WithdrawalStatus.TRANSFERRING
                || transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS) {
            return CallbackProcessingResult.OUTCOME_CONFLICT;
        }

        Instant completedAt = clock.instant();
        if (outcome == TransferOutcome.SUCCEEDED) {
            Preconditions.checkCondition(withdrawals.transitionStatus(
                            withdrawal.getId(),
                            WithdrawalStatus.TRANSFERRING,
                            WithdrawalStatus.PAID,
                            null,
                            completedAt,
                            null) == 1,
                    messages.get("system.withdrawal.state.changed"));
            Preconditions.checkError(customers.increaseWithdrawTotal(
                            withdrawal.getCustomerId(), withdrawal.getAmount()),
                    messages.get("system.withdrawal.total.update.failed"));
            transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        } else {
            release.release(withdrawal);
            Preconditions.checkCondition(withdrawals.transitionStatus(
                            withdrawal.getId(),
                            WithdrawalStatus.TRANSFERRING,
                            WithdrawalStatus.TRANSFER_FAILED,
                            null,
                            null,
                            null) == 1,
                    messages.get("system.withdrawal.state.changed"));
            transaction.setStatus(PaymentTransactionStatus.FAILED);
        }
        transaction.setCompletionSource(source);
        transaction.setCompletionAdminId(adminId);
        transaction.setCompletionTime(completedAt);
        transaction.setCompletionReason(reason);
        Preconditions.checkError(transactions.updateById(transaction),
                messages.get("system.withdrawal.transfer.complete.failed"));
        return CallbackProcessingResult.APPLIED;
    }

    private TransferRecords getByTransactionNo(String transactionNo) {
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                transactionNo, true);
        WithdrawalBo withdrawal = transaction == null
                || transaction.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawals.selectByIdForUpdate(transaction.getRefId());
        Preconditions.checkCondition(withdrawal != null,
                messages.get("system.withdrawal.notFound"));
        Preconditions.checkArgument(transaction.getAmount().compareTo(
                        withdrawal.getNetAmount()) == 0,
                messages.get("system.withdrawal.transfer.callback.invalid"));
        return new TransferRecords(withdrawal, transaction);
    }

    private CallbackProcessingResult finalResult(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction,
            TransferOutcome outcome) {
        boolean succeeded = withdrawal.getStatus() == WithdrawalStatus.PAID
                && transaction.getStatus() == PaymentTransactionStatus.COMPLETED;
        boolean failed = withdrawal.getStatus() == WithdrawalStatus.TRANSFER_FAILED
                && transaction.getStatus() == PaymentTransactionStatus.FAILED;
        if (succeeded) {
            return outcome == TransferOutcome.SUCCEEDED
                    ? CallbackProcessingResult.DUPLICATE
                    : CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        if (failed) {
            return outcome == TransferOutcome.FAILED
                    ? CallbackProcessingResult.DUPLICATE
                    : CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        return null;
    }

    private void applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        Preconditions.checkArgument(StringUtils.isNotBlank(providerTransactionNo),
                messages.get("system.withdrawal.transfer.callback.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                messages.get("system.withdrawal.transfer.callback.invalid"));
    }

    private void validateReconciliation(
            Long withdrawalId,
            Long adminId,
            String reason) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0
                        && adminId != null && adminId > 0
                        && StringUtils.isNotEmpty(reason)
                        && reason.codePointCount(0, reason.length()) <= 500
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(reason),
                messages.get("system.withdrawal.transfer.reconciliation.invalid"));
    }

    private record TransferRecords(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction) {
    }
}
