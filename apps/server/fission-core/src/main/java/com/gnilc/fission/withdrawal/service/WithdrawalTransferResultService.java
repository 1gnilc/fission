package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.TransferInitiationResult;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.WithdrawalTransferStateRules;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.apache.commons.lang3.StringUtils;
import lombok.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在事务中原子应用代付同步结果，防止同步响应覆盖先到的 Callback。
 */
@Service
public class WithdrawalTransferResultService {
    private final WithdrawalDao withdrawalDao;
    private final PaymentTransactionService paymentTransactionService;
    private final I18nMessageService i18nMessageService;

    public WithdrawalTransferResultService(
            WithdrawalDao withdrawalDao,
            PaymentTransactionService paymentTransactionService,
            I18nMessageService i18nMessageService) {
        this.withdrawalDao = withdrawalDao;
        this.paymentTransactionService = paymentTransactionService;
        this.i18nMessageService = i18nMessageService;
    }

    /** 将可信受理结果写入 Attempt，并把提现推进到 TRANSFERRING。 */
    @Transactional
    public TransferInitiationApplyResult recordAccepted(
            String transactionNo,
            TransferInitiationResult result) {
        Preconditions.checkArgument(result != null,
                message("result.invalid"));
        LockedAttempt attempt = lockAttempt(transactionNo);
        // Callback 或人工处理已改变状态时不覆盖现有事实，由调用方刷新页面。
        if (!isInitiating(attempt)) {
            return TransferInitiationApplyResult.STATE_CHANGED;
        }
        applyProviderTransactionNo(
                attempt.getTransaction(), result.getProviderTransactionNo());
        attempt.getTransaction().setErrorMsg(null);
        Preconditions.checkError(
                paymentTransactionService.updateById(attempt.getTransaction()),
                message("result.failed"));
        transitionTo(
                attempt.getWithdrawal(), WithdrawalStatus.TRANSFERRING);
        return TransferInitiationApplyResult.APPLIED;
    }

    /** 记录确定失败并允许 Admin 创建新的代付 Attempt。 */
    @Transactional
    public TransferInitiationApplyResult recordFailedAndRetryPending(
            String transactionNo,
            String errorMessage) {
        LockedAttempt attempt = lockAttempt(transactionNo);
        if (!isInitiating(attempt)) {
            return TransferInitiationApplyResult.STATE_CHANGED;
        }
        attempt.getTransaction().setStatus(PaymentTransactionStatus.FAILED);
        attempt.getTransaction().setErrorMsg(PaymentErrorSanitizer.sanitize(
                errorMessage, "Transfer initiation failed."));
        Preconditions.checkError(
                paymentTransactionService.updateById(attempt.getTransaction()),
                message("result.failed"));
        transitionTo(
                attempt.getWithdrawal(), WithdrawalStatus.TRANSFER_RETRY_PENDING);
        return TransferInitiationApplyResult.APPLIED;
    }

    /** 记录脱敏诊断，但保留 TRANSFER_INITIATING + IN_PROGRESS。 */
    @Transactional
    public TransferInitiationApplyResult recordUncertain(
            String transactionNo,
            String errorMessage) {
        LockedAttempt attempt = lockAttempt(transactionNo);
        if (!isInitiating(attempt)) {
            return TransferInitiationApplyResult.STATE_CHANGED;
        }
        attempt.getTransaction().setErrorMsg(PaymentErrorSanitizer.sanitize(
                errorMessage, "Transfer initiation result is uncertain."));
        Preconditions.checkError(
                paymentTransactionService.updateById(attempt.getTransaction()),
                message("result.failed"));
        return TransferInitiationApplyResult.APPLIED;
    }

    /** 同时锁定 Withdrawal 与目标 Attempt，建立状态迁移的一致读取视图。 */
    private LockedAttempt lockAttempt(String transactionNo) {
        PaymentTransactionBo lookup = paymentTransactionService
                .getByTransactionNo(transactionNo, false);
        WithdrawalBo withdrawal = lookup == null
                || lookup.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawalDao.selectByIdForUpdate(lookup.getRefId());
        PaymentTransactionBo transaction = withdrawal == null
                ? null
                : paymentTransactionService.getByTransactionNo(
                transactionNo, true);
        Preconditions.checkCondition(withdrawal != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        Preconditions.checkCondition(transaction != null
                        && transaction.getType()
                        == PaymentTransactionType.WITHDRAWAL
                        && withdrawal.getId().equals(transaction.getRefId()),
                message("result.invalid"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        return new LockedAttempt(withdrawal, transaction);
    }

    private boolean isInitiating(LockedAttempt attempt) {
        return attempt.getWithdrawal().getStatus()
                == WithdrawalStatus.TRANSFER_INITIATING
                && attempt.getTransaction().getStatus()
                == PaymentTransactionStatus.IN_PROGRESS;
    }

    private void transitionTo(
            WithdrawalBo withdrawal,
            WithdrawalStatus target) {
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        withdrawal.getId(),
                        WithdrawalStatus.TRANSFER_INITIATING,
                        target,
                        null,
                        null,
                        null) == 1,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    private void applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        Preconditions.checkArgument(StringUtils.isNotBlank(providerTransactionNo),
                message("result.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                message("result.invalid"));
    }

    private String message(String suffix) {
        return i18nMessageService.get(
                "system.withdrawal.transfer." + suffix);
    }

    @Value
    private static class LockedAttempt {
        WithdrawalBo withdrawal;
        PaymentTransactionBo transaction;
    }
}
