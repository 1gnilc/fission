package com.gnilc.fission.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Deposit 发起阶段的短事务持久化边界。 */
@Service
public class DepositPersistenceService {
    private final DepositRecordService depositRecordService;
    private final PaymentTransactionService paymentTransactionService;
    private final I18nMessageService i18nMessageService;

    public DepositPersistenceService(
            DepositRecordService depositRecordService,
            PaymentTransactionService paymentTransactionService,
            I18nMessageService i18nMessageService) {
        this.depositRecordService = depositRecordService;
        this.paymentTransactionService = paymentTransactionService;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional
    public DepositRecords create(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkError(depositRecordService.save(deposit),
                i18nMessageService.get("system.deposit.create.failed"));
        transaction.setRefId(deposit.getId());
        Preconditions.checkError(paymentTransactionService.save(transaction),
                i18nMessageService.get("system.deposit.create.failed"));
        return new DepositRecords(deposit, transaction);
    }

    @Transactional
    public DepositRecords completeInitiation(
            DepositRecords records,
            String checkoutUrl,
            String providerTransactionNo) {
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                records.getTransaction().getTransactionNo(), true);
        DepositBo deposit = depositRecordService.getById(transaction == null
                ? null : transaction.getRefId(), true);
        requirePair(deposit, transaction);
        if (transaction.getCheckoutUrl() != null) {
            Preconditions.checkError(transaction.getCheckoutUrl().equals(checkoutUrl),
                    i18nMessageService.get("system.deposit.state.conflict"));
        } else {
            transaction.setCheckoutUrl(checkoutUrl);
        }
        if (transaction.getProviderTransactionNo() != null) {
            Preconditions.checkError(transaction.getProviderTransactionNo().equals(
                            providerTransactionNo),
                    i18nMessageService.get("system.deposit.state.conflict"));
        } else {
            transaction.setProviderTransactionNo(providerTransactionNo);
        }
        Preconditions.checkError(paymentTransactionService.updateById(transaction),
                i18nMessageService.get("system.deposit.create.failed"));
        return new DepositRecords(deposit, transaction);
    }

    @Transactional
    public boolean closeInitiation(DepositRecords records) {
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                records.getTransaction().getTransactionNo(), true);
        DepositBo deposit = depositRecordService.getById(transaction == null
                ? null : transaction.getRefId(), true);
        requirePair(deposit, transaction);
        if (transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS
                || deposit.getStatus() != DepositStatus.PENDING) {
            return false;
        }
        transaction.setStatus(PaymentTransactionStatus.CLOSED);
        deposit.setStatus(DepositStatus.CANCELLED);
        Preconditions.checkError(paymentTransactionService.updateById(transaction)
                        && depositRecordService.updateById(deposit),
                i18nMessageService.get("system.deposit.create.failed"));
        return true;
    }

    @Transactional
    public boolean closeStale(String transactionNo, Instant createdBefore) {
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                transactionNo, true);
        DepositBo deposit = depositRecordService.getById(transaction == null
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
        Preconditions.checkError(paymentTransactionService.updateById(transaction)
                        && depositRecordService.updateById(deposit),
                i18nMessageService.get("system.deposit.create.failed"));
        return true;
    }

    public DepositRecords getRecords(String transactionNo) {
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                transactionNo, false);
        DepositBo deposit = depositRecordService.getById(transaction == null
                ? null : transaction.getRefId(), false);
        requirePair(deposit, transaction);
        return new DepositRecords(deposit, transaction);
    }

    private void requirePair(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkError(deposit != null && transaction != null
                        && transaction.getType() == PaymentTransactionType.DEPOSIT
                        && deposit.getId().equals(transaction.getRefId()),
                i18nMessageService.get("system.deposit.state.conflict"));
    }
}
