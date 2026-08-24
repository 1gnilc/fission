package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.payment.callback.CallbackProcessingResult;
import com.gnilc.fission.payment.callback.TransferCallback;
import com.gnilc.fission.payment.callback.TransferCallbackProcessor;
import com.gnilc.fission.payment.callback.TransferOutcome;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.WithdrawalTransferStateRules;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class WithdrawalCompletionService implements TransferCallbackProcessor {
    private final WithdrawalDao withdrawalDao;
    private final PaymentTransactionService paymentTransactionService;
    private final CustomerService customerService;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public WithdrawalCompletionService(
            WithdrawalDao withdrawalDao,
            PaymentTransactionService paymentTransactionService,
            CustomerService customerService,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.withdrawalDao = withdrawalDao;
        this.paymentTransactionService = paymentTransactionService;
        this.customerService = customerService;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    @Transactional
    public CallbackProcessingResult process(TransferCallback callback) {
        Preconditions.checkArgument(callback != null
                        && callback.getOutcome() != null
                        && callback.getAmount() != null,
                message("callback.invalid"));
        TransferRecords records = getByTransactionNo(callback.getTransactionNo());
        Preconditions.checkArgument(callback.getAmount().compareTo(
                        records.getTransaction().getAmount()) == 0,
                message("callback.invalid"));
        applyProviderTransactionNo(
                records.getTransaction(), callback.getProviderTransactionNo());
        return apply(records, callback.getOutcome(),
                PaymentCompletionSource.PROVIDER, null, null);
    }

    @Transactional
    public void confirmAcknowledged(
            Long withdrawalId, Long adminId, String reason) {
        validateReconciliation(withdrawalId, adminId, reason);
        TransferRecords records = getActiveRecords(withdrawalId);
        WithdrawalStatus status = records.getWithdrawal().getStatus();
        Preconditions.checkCondition(status == WithdrawalStatus.TRANSFER_INITIATING
                        || status == WithdrawalStatus.TRANSFERRING,
                i18nMessageService.get("system.withdrawal.state.changed"));
        if (status == WithdrawalStatus.TRANSFER_INITIATING) {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawalId,
                            WithdrawalStatus.TRANSFER_INITIATING,
                            WithdrawalStatus.TRANSFERRING,
                            null,
                            null,
                            null) == 1,
                    i18nMessageService.get(
                            "system.withdrawal.state.changed"));
        }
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
        TransferRecords records = getActiveRecords(withdrawalId);
        CallbackProcessingResult result = apply(
                records, outcome, PaymentCompletionSource.ADMIN, adminId, reason);
        Preconditions.checkCondition(result == CallbackProcessingResult.APPLIED,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    private CallbackProcessingResult apply(
            TransferRecords records,
            TransferOutcome outcome,
            PaymentCompletionSource source,
            Long adminId,
            String reason) {
        WithdrawalBo withdrawal = records.getWithdrawal();
        PaymentTransactionBo transaction = records.getTransaction();
        CallbackProcessingResult existing = finalResult(transaction, outcome);
        if (existing != null) {
            return existing;
        }
        if (!isActiveStatus(withdrawal.getStatus())
                || transaction.getStatus()
                != PaymentTransactionStatus.IN_PROGRESS) {
            return CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        PaymentTransactionBo active = paymentTransactionService.getActiveTransfer(
                withdrawal.getId(), true);
        if (active == null || !active.getId().equals(transaction.getId())) {
            return CallbackProcessingResult.OUTCOME_CONFLICT;
        }

        Instant completedAt = clock.instant();
        WithdrawalStatus expected = withdrawal.getStatus();
        if (outcome == TransferOutcome.SUCCEEDED) {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawal.getId(),
                            expected,
                            WithdrawalStatus.PAID,
                            null,
                            completedAt,
                            null) == 1,
                    i18nMessageService.get("system.withdrawal.state.changed"));
            Preconditions.checkError(customerService.increaseWithdrawTotal(
                            withdrawal.getCustomerId(), withdrawal.getAmount()),
                    i18nMessageService.get(
                            "system.withdrawal.total.update.failed"));
            transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        } else {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawal.getId(),
                            expected,
                            WithdrawalStatus.TRANSFER_RETRY_PENDING,
                            null,
                            null,
                            null) == 1,
                    i18nMessageService.get("system.withdrawal.state.changed"));
            transaction.setStatus(PaymentTransactionStatus.FAILED);
        }
        transaction.setCompletionSource(source);
        transaction.setCompletionAdminId(adminId);
        transaction.setCompletionTime(completedAt);
        transaction.setCompletionReason(reason);
        Preconditions.checkError(paymentTransactionService.updateById(transaction),
                message("complete.failed"));
        return CallbackProcessingResult.APPLIED;
    }

    private TransferRecords getByTransactionNo(String transactionNo) {
        PaymentTransactionBo lookup = paymentTransactionService.getByTransactionNo(
                transactionNo, false);
        WithdrawalBo withdrawal = lookup == null
                || lookup.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawalDao.selectByIdForUpdate(lookup.getRefId());
        PaymentTransactionBo transaction = withdrawal == null
                ? null
                : paymentTransactionService.getByTransactionNo(
                transactionNo, true);
        Preconditions.checkCondition(withdrawal != null && transaction != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        Preconditions.checkArgument(transaction.getAmount().compareTo(
                        withdrawal.getNetAmount()) == 0,
                message("callback.invalid"));
        return new TransferRecords(withdrawal, transaction);
    }

    private TransferRecords getActiveRecords(Long withdrawalId) {
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(withdrawalId);
        PaymentTransactionBo transaction = withdrawal == null
                ? null
                : paymentTransactionService.getActiveTransfer(withdrawalId, true);
        if (withdrawal != null) {
            WithdrawalTransferStateRules.requireValid(
                    withdrawal.getId(),
                    withdrawal.getStatus(),
                    withdrawal.getTerminationReason(),
                    paymentTransactionService.getTransferHistory(withdrawal.getId()));
        }
        Preconditions.checkCondition(withdrawal != null
                        && transaction != null
                        && isActiveStatus(withdrawal.getStatus()),
                i18nMessageService.get("system.withdrawal.state.changed"));
        return new TransferRecords(withdrawal, transaction);
    }

    private CallbackProcessingResult finalResult(
            PaymentTransactionBo transaction,
            TransferOutcome outcome) {
        if (transaction.getStatus() == PaymentTransactionStatus.COMPLETED) {
            return outcome == TransferOutcome.SUCCEEDED
                    ? CallbackProcessingResult.DUPLICATE
                    : CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        if (transaction.getStatus() == PaymentTransactionStatus.FAILED) {
            return outcome == TransferOutcome.FAILED
                    ? CallbackProcessingResult.DUPLICATE
                    : CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        return null;
    }

    private boolean isActiveStatus(WithdrawalStatus status) {
        return status == WithdrawalStatus.TRANSFER_INITIATING
                || status == WithdrawalStatus.TRANSFERRING;
    }

    private void applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        Preconditions.checkArgument(StringUtils.isNotBlank(providerTransactionNo),
                message("callback.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                message("callback.invalid"));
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
                message("reconciliation.invalid"));
    }

    private String message(String suffix) {
        return i18nMessageService.get(
                "system.withdrawal.transfer." + suffix);
    }

    @Value
    private static class TransferRecords {
        WithdrawalBo withdrawal;
        PaymentTransactionBo transaction;
    }
}
