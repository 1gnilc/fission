package com.gnilc.novum.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Deposit 发起阶段的短事务持久化边界。 */
@Service
public class DepositPersistenceService {
    private final DepositRecordService deposits;
    private final PaymentTransactionService transactions;
    private final I18nMessageService messages;

    public DepositPersistenceService(
            DepositRecordService deposits,
            PaymentTransactionService transactions,
            I18nMessageService messages) {
        this.deposits = deposits;
        this.transactions = transactions;
        this.messages = messages;
    }

    @Transactional
    public DepositRecords create(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkError(deposits.save(deposit),
                messages.get("system.deposit.create.failed"));
        transaction.setDepositId(deposit.getId());
        Preconditions.checkError(transactions.save(transaction),
                messages.get("system.deposit.create.failed"));
        return new DepositRecords(deposit, transaction);
    }

    @Transactional
    public DepositRecords completeInitiation(DepositRecords records, String payUrl) {
        PaymentTransactionBo transaction = transactions.getByTxnId(
                records.transaction().getTxnId(), true);
        DepositBo deposit = deposits.getByTxnId(records.deposit().getTxnId(), true);
        requirePair(deposit, transaction);
        if (transaction.getPayUrl() != null) {
            Preconditions.checkError(transaction.getPayUrl().equals(payUrl),
                    messages.get("system.deposit.state.conflict"));
        } else {
            transaction.setPayUrl(payUrl);
            Preconditions.checkError(transactions.updateById(transaction),
                    messages.get("system.deposit.create.failed"));
        }
        return new DepositRecords(deposit, transaction);
    }

    @Transactional
    public boolean closeInitiation(DepositRecords records) {
        PaymentTransactionBo transaction = transactions.getByTxnId(
                records.transaction().getTxnId(), true);
        DepositBo deposit = deposits.getByTxnId(records.deposit().getTxnId(), true);
        requirePair(deposit, transaction);
        if (transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS
                || deposit.getStatus() != DepositStatus.PENDING) {
            return false;
        }
        transaction.setStatus(PaymentTransactionStatus.CLOSED);
        deposit.setStatus(DepositStatus.CANCELLED);
        Preconditions.checkError(transactions.updateById(transaction)
                        && deposits.updateById(deposit),
                messages.get("system.deposit.create.failed"));
        return true;
    }

    @Transactional
    public boolean closeStale(String txnId, Instant createdBefore) {
        PaymentTransactionBo transaction = transactions.getByTxnId(txnId, true);
        DepositBo deposit = deposits.getByTxnId(txnId, true);
        requirePair(deposit, transaction);
        if (createdBefore == null
                || transaction.getCreateTime() == null
                || !transaction.getCreateTime().isBefore(createdBefore)
                || transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS
                || deposit.getStatus() != DepositStatus.PENDING) {
            return false;
        }
        transaction.setStatus(PaymentTransactionStatus.CLOSED);
        deposit.setStatus(DepositStatus.CANCELLED);
        Preconditions.checkError(transactions.updateById(transaction)
                        && deposits.updateById(deposit),
                messages.get("system.deposit.create.failed"));
        return true;
    }

    public DepositRecords getRecords(String txnId) {
        DepositBo deposit = deposits.getByTxnId(txnId, false);
        PaymentTransactionBo transaction = transactions.getByTxnId(txnId, false);
        requirePair(deposit, transaction);
        return new DepositRecords(deposit, transaction);
    }

    private void requirePair(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkError(deposit != null && transaction != null
                        && deposit.getId().equals(transaction.getDepositId()),
                messages.get("system.deposit.state.conflict"));
    }
}
