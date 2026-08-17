package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.payment.PaymentErrorSanitizer;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.payment.strategy.TransferInitiationResult;
import com.gnilc.novum.payment.strategy.TransferInitiationStatus;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WithdrawalTransferResultService {
    private static final String UNCERTAIN = "Transfer initiation result is uncertain.";

    private final WithdrawalDao withdrawals;
    private final PaymentTransactionService transactions;
    private final I18nMessageService messages;

    public WithdrawalTransferResultService(
            WithdrawalDao withdrawals,
            PaymentTransactionService transactions,
            I18nMessageService messages) {
        this.withdrawals = withdrawals;
        this.transactions = transactions;
        this.messages = messages;
    }

    @Transactional
    public void record(String transactionNo, TransferInitiationResult result) {
        Preconditions.checkArgument(result != null && result.status() != null,
                messages.get("system.withdrawal.transfer.result.invalid"));
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                transactionNo, true);
        WithdrawalBo withdrawal = transaction == null
                || transaction.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawals.selectByIdForUpdate(transaction.getRefId());
        Preconditions.checkCondition(withdrawal != null,
                messages.get("system.withdrawal.notFound"));
        if (withdrawal.getStatus() != WithdrawalStatus.TRANSFERRING
                || transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS) {
            return;
        }
        applyProviderTransactionNo(transaction, result.providerTransactionNo());
        Preconditions.checkError(transactions.updateById(transaction),
                messages.get("system.withdrawal.transfer.result.failed"));
        String errorMsg = result.status() == TransferInitiationStatus.ACCEPTED
                ? null
                : PaymentErrorSanitizer.sanitize(result.errorMessage(), UNCERTAIN);
        Preconditions.checkCondition(withdrawals.updateTransferError(
                        withdrawal.getId(), WithdrawalStatus.TRANSFERRING,
                        errorMsg) == 1,
                messages.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void recordPreClaimError(Long withdrawalId, String errorMessage) {
        if (withdrawalId == null || withdrawalId <= 0) {
            return;
        }
        withdrawals.updateTransferError(
                withdrawalId,
                WithdrawalStatus.APPROVED,
                PaymentErrorSanitizer.sanitize(errorMessage, UNCERTAIN));
    }

    private void applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        if (StringUtils.isBlank(providerTransactionNo)) {
            return;
        }
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                messages.get("system.withdrawal.transfer.result.invalid"));
    }

}
