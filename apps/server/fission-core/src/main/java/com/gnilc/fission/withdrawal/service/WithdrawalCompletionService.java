package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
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
public class WithdrawalCompletionService {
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

    @Transactional
    public PaymentSubTransactionStatus apply(
            VerifiedPaymentSubTransaction command) {
        Preconditions.checkArgument(command != null
                        && command.getOutcome() != null
                        && command.getAmount() != null,
                i18nMessageService.get("system.withdrawal.transfer.callback.invalid"));
        TransferRecords records = getByTransactionNo(command.getTransactionNo());
        Preconditions.checkArgument(command.getAmount().compareTo(
                        records.getTransaction().getAmount()) == 0,
                i18nMessageService.get("system.withdrawal.transfer.callback.invalid"));
        if (command.getSource() == PaymentCompletionSource.PROVIDER
                || command.getProviderTransactionNo() != null) {
            applyProviderTransactionNo(
                    records.getTransaction(), command.getProviderTransactionNo());
        }
        return apply(records, command.getOutcome(),
                command.getSource(), command.getAdminId(), command.getReason());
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

    private PaymentSubTransactionStatus apply(
            TransferRecords records,
            PaymentSubTransactionOutcome outcome,
            PaymentCompletionSource source,
            Long adminId,
            String reason) {
        WithdrawalBo withdrawal = records.getWithdrawal();
        PaymentTransactionBo transaction = records.getTransaction();
        if (!isActiveStatus(withdrawal.getStatus())
                || transaction.getStatus()
                != PaymentTransactionStatus.IN_PROGRESS) {
            return PaymentSubTransactionStatus.CONFLICT;
        }
        PaymentTransactionBo active = paymentTransactionService.getActiveTransfer(
                withdrawal.getId(), true);
        if (active == null || !active.getId().equals(transaction.getId())) {
            return PaymentSubTransactionStatus.CONFLICT;
        }

        Instant completedAt = clock.instant();
        WithdrawalStatus expected = withdrawal.getStatus();
        if (outcome == PaymentSubTransactionOutcome.SUCCEEDED) {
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
                i18nMessageService.get("system.withdrawal.transfer.complete.failed"));
        return PaymentSubTransactionStatus.APPLIED;
    }

    private TransferRecords getByTransactionNo(String transactionNo) {
        PaymentTransactionBo transaction = paymentTransactionService
                .getByTransactionNo(transactionNo, true);
        WithdrawalBo withdrawal = transaction == null
                || transaction.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawalDao.selectByIdForUpdate(transaction.getRefId());
        Preconditions.checkCondition(withdrawal != null && transaction != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        Preconditions.checkArgument(transaction.getAmount().compareTo(
                        withdrawal.getNetAmount()) == 0,
                i18nMessageService.get("system.withdrawal.transfer.callback.invalid"));
        return new TransferRecords(withdrawal, transaction);
    }

    private TransferRecords getActiveRecords(Long withdrawalId) {
        PaymentTransactionBo lookup = paymentTransactionService.getActiveTransfer(
                withdrawalId, false);
        PaymentTransactionBo transaction = lookup == null
                ? null
                : paymentTransactionService.getByTransactionNo(
                lookup.getTransactionNo(), true);
        WithdrawalBo withdrawal = transaction == null
                ? null
                : withdrawalDao.selectByIdForUpdate(withdrawalId);
        if (withdrawal != null) {
            WithdrawalTransferStateRules.requireValid(
                    withdrawal.getId(),
                    withdrawal.getStatus(),
                    withdrawal.getTerminationReason(),
                    paymentTransactionService.getTransferHistory(withdrawal.getId()));
        }
        Preconditions.checkCondition(withdrawal != null
                        && transaction != null
                        && withdrawal.getId().equals(transaction.getRefId())
                        && transaction.getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS
                        && isActiveStatus(withdrawal.getStatus()),
                i18nMessageService.get("system.withdrawal.state.changed"));
        return new TransferRecords(withdrawal, transaction);
    }

    private boolean isActiveStatus(WithdrawalStatus status) {
        return status == WithdrawalStatus.TRANSFER_INITIATING
                || status == WithdrawalStatus.TRANSFERRING;
    }

    private void applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        Preconditions.checkArgument(StringUtils.isNotBlank(providerTransactionNo),
                i18nMessageService.get("system.withdrawal.transfer.callback.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                i18nMessageService.get("system.withdrawal.transfer.callback.invalid"));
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
                i18nMessageService.get("system.withdrawal.transfer.reconciliation.invalid"));
    }

    @Value
    private static class TransferRecords {
        WithdrawalBo withdrawal;
        PaymentTransactionBo transaction;
    }
}
