package com.gnilc.novum.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.payment.callback.CallbackProcessingResult;
import com.gnilc.novum.payment.callback.CollectionCallback;
import com.gnilc.novum.payment.callback.CollectionCallbackProcessor;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.referral.service.ReferralSettlementService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.utils.DecimalRules;
import com.gnilc.novum.utils.IdUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class DepositCompletionService implements CollectionCallbackProcessor {
    private final DepositRecordService deposits;
    private final PaymentTransactionService transactions;
    private final CustomerService customers;
    private final CustomerLedgerService ledger;
    private final ReferralSettlementService referralSettlement;
    private final Clock clock;
    private final I18nMessageService messages;

    public DepositCompletionService(
            DepositRecordService deposits,
            PaymentTransactionService transactions,
            CustomerService customers,
            CustomerLedgerService ledger,
            ReferralSettlementService referralSettlement,
            Clock clock,
            I18nMessageService messages) {
        this.deposits = deposits;
        this.transactions = transactions;
        this.customers = customers;
        this.ledger = ledger;
        this.referralSettlement = referralSettlement;
        this.clock = clock;
        this.messages = messages;
    }

    @Override
    @Transactional
    public CallbackProcessingResult process(CollectionCallback callback) {
        Preconditions.checkArgument(callback != null,
                messages.get("system.deposit.completion.invalid"));
        DepositCompletionResult result = completeInternal(
                new DepositCompletionCommand(
                        callback.transactionNo(),
                        callback.collectedAmount(),
                        PaymentCompletionSource.PROVIDER,
                        null,
                        null),
                callback.providerTransactionNo(),
                true);
        if (result == null) {
            return CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        return result.duplicate()
                ? CallbackProcessingResult.DUPLICATE
                : CallbackProcessingResult.APPLIED;
    }

    @Transactional
    public DepositCompletionResult complete(DepositCompletionCommand command) {
        return completeInternal(command, null, false);
    }

    private DepositCompletionResult completeInternal(
            DepositCompletionCommand command,
            String providerTransactionNo,
            boolean returnConflict) {
        validateCommand(command);
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                command.transactionNo(), true);
        DepositBo deposit = deposits.getById(transaction == null
                ? null : transaction.getRefId(), true);
        requirePair(deposit, transaction);
        Preconditions.checkArgument(command.amount().compareTo(deposit.getPrincipal()) == 0,
                messages.get("system.deposit.completion.amount.mismatch"));
        if (transaction.getStatus() == PaymentTransactionStatus.COMPLETED
                && deposit.getStatus() == DepositStatus.PAID) {
            return result(deposit, transaction, true);
        }
        boolean active = transaction.getStatus() == PaymentTransactionStatus.IN_PROGRESS
                && deposit.getStatus() == DepositStatus.PENDING;
        boolean closed = transaction.getStatus() == PaymentTransactionStatus.CLOSED
                && deposit.getStatus() == DepositStatus.CANCELLED;
        if (!active && !closed && returnConflict) {
            return null;
        }
        Preconditions.checkCondition(active || closed,
                messages.get("system.deposit.state.conflict"));
        applyProviderTransactionNo(transaction, providerTransactionNo);

        CustomerBo customer = customers.getCustomer(deposit.getCustomerId(), true);
        Preconditions.checkError(customer != null && customer.getBalance() != null,
                messages.get("system.customer.notFound"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkError(customers.completeDepositBalance(
                        customer.getId(), deposit.getCredit(), deposit.getPrincipal()),
                messages.get("system.customer.balance.update.failed"));
        appendLedger(customer.getId(), deposit.getPrincipal(), LedgerType.DEPOSIT,
                transaction.getTransactionNo(), before,
                before.add(deposit.getPrincipal()));
        if (deposit.getGift().signum() > 0) {
            BigDecimal giftBefore = before.add(deposit.getPrincipal());
            appendLedger(customer.getId(), deposit.getGift(), LedgerType.DEPOSIT_GIFT,
                    transaction.getTransactionNo(), giftBefore,
                    giftBefore.add(deposit.getGift()));
        }
        referralSettlement.settle(customer, deposit.getPrincipal(),
                transaction.getTransactionNo());

        Instant completedAt = clock.instant();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setCompletionSource(command.source());
        transaction.setCompletionAdminId(command.adminId());
        transaction.setCompletionTime(completedAt);
        transaction.setCompletionReason(command.reason());
        deposit.setStatus(DepositStatus.PAID);
        deposit.setPaidTime(completedAt);
        Preconditions.checkError(transactions.updateById(transaction)
                        && deposits.updateById(deposit),
                messages.get("system.deposit.completion.failed"));
        return result(deposit, transaction, false);
    }

    private void validateCommand(DepositCompletionCommand command) {
        Preconditions.checkArgument(command != null
                        && IdUtils.isValidTransactionNo(command.transactionNo())
                        && command.amount() != null
                        && command.amount().signum() > 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(command.amount())
                        && command.source() != null,
                messages.get("system.deposit.completion.invalid"));
        if (command.source() == PaymentCompletionSource.ADMIN) {
            String reason = command.reason();
            Preconditions.checkArgument(command.adminId() != null
                            && command.adminId() > 0
                            && StringUtils.isNotEmpty(reason)
                            && reason.codePointCount(0, reason.length()) <= 500
                            && !ClientBusinessStringRules.hasBoundaryWhitespace(reason),
                    messages.get("system.deposit.completion.reason.invalid"));
        } else {
            Preconditions.checkArgument(command.adminId() == null
                            && command.reason() == null,
                    messages.get("system.deposit.completion.invalid"));
        }
    }

    private void requirePair(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkCondition(deposit != null && transaction != null
                        && transaction.getType() == PaymentTransactionType.DEPOSIT
                        && deposit.getId().equals(transaction.getRefId()),
                messages.get("system.deposit.notFound"));
    }

    private void applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        if (providerTransactionNo == null) {
            return;
        }
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                messages.get("system.deposit.state.conflict"));
    }

    private void appendLedger(
            Long customerId,
            BigDecimal amount,
            LedgerType type,
            String ref,
            BigDecimal before,
            BigDecimal after) {
        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customerId);
        entry.setAmount(amount);
        entry.setDirection(LedgerDirection.INCOME);
        entry.setType(type);
        entry.setRef(ref);
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(after);
        Preconditions.checkError(ledger.append(entry),
                messages.get("system.deposit.completion.failed"));
    }

    private DepositCompletionResult result(
            DepositBo deposit,
            PaymentTransactionBo transaction,
            boolean duplicate) {
        return new DepositCompletionResult(
                transaction.getTransactionNo(),
                deposit.getCredit(),
                transaction.getCompletionSource(),
                transaction.getCompletionTime(),
                duplicate);
    }
}
