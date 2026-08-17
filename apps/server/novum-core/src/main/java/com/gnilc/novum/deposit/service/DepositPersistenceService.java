package com.gnilc.novum.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentTransactionService;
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
        transaction.setRefId(deposit.getId());
        Preconditions.checkError(transactions.save(transaction),
                messages.get("system.deposit.create.failed"));
        return new DepositRecords(deposit, transaction);
    }

    @Transactional
    public DepositRecords completeInitiation(
            DepositRecords records,
            String checkoutUrl,
            String providerTransactionNo) {
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                records.transaction().getTransactionNo(), true);
        DepositBo deposit = deposits.getById(transaction == null
                ? null : transaction.getRefId(), true);
        requirePair(deposit, transaction);
        if (transaction.getCheckoutUrl() != null) {
            Preconditions.checkError(transaction.getCheckoutUrl().equals(checkoutUrl),
                    messages.get("system.deposit.state.conflict"));
        } else {
            transaction.setCheckoutUrl(checkoutUrl);
        }
        if (transaction.getProviderTransactionNo() != null) {
            Preconditions.checkError(transaction.getProviderTransactionNo().equals(
                            providerTransactionNo),
                    messages.get("system.deposit.state.conflict"));
        } else {
            transaction.setProviderTransactionNo(providerTransactionNo);
        }
        Preconditions.checkError(transactions.updateById(transaction),
                messages.get("system.deposit.create.failed"));
        return new DepositRecords(deposit, transaction);
    }

    @Transactional
    public boolean closeInitiation(DepositRecords records) {
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                records.transaction().getTransactionNo(), true);
        DepositBo deposit = deposits.getById(transaction == null
                ? null : transaction.getRefId(), true);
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
    public boolean closeStale(String transactionNo, Instant createdBefore) {
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                transactionNo, true);
        DepositBo deposit = deposits.getById(transaction == null
                ? null : transaction.getRefId(), true);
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

    public DepositRecords getRecords(String transactionNo) {
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                transactionNo, false);
        DepositBo deposit = deposits.getById(transaction == null
                ? null : transaction.getRefId(), false);
        requirePair(deposit, transaction);
        return new DepositRecords(deposit, transaction);
    }

    private void requirePair(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkError(deposit != null && transaction != null
                        && transaction.getType() == PaymentTransactionType.DEPOSIT
                        && deposit.getId().equals(transaction.getRefId()),
                messages.get("system.deposit.state.conflict"));
    }
}
