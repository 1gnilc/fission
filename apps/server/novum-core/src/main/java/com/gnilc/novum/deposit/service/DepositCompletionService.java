package com.gnilc.novum.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.utils.DecimalRules;
import com.gnilc.novum.utils.IdUtils;
import com.gnilc.novum.referral.service.ReferralSettlementService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

/** Deposit Principal、Gift 与状态的一次性完成事务。 */
@Service
public class DepositCompletionService {
    private final DepositRecordService deposits;
    private final PaymentTransactionService transactions;
    private final CustomerService customers;
    private final CustomerLedgerService ledger;
    private final PaymentCallbackLogService callbackLogs;
    private final ReferralSettlementService referralSettlement;
    private final Clock clock;
    private final I18nMessageService messages;

    public DepositCompletionService(
            DepositRecordService deposits,
            PaymentTransactionService transactions,
            CustomerService customers,
            CustomerLedgerService ledger,
            PaymentCallbackLogService callbackLogs,
            ReferralSettlementService referralSettlement,
            Clock clock,
            I18nMessageService messages) {
        this.deposits = deposits;
        this.transactions = transactions;
        this.customers = customers;
        this.ledger = ledger;
        this.callbackLogs = callbackLogs;
        this.referralSettlement = referralSettlement;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional
    public DepositCompletionResult complete(DepositCompletionCommand command) {
        validateCommand(command);
        PaymentTransactionBo transaction = transactions.getByTxnId(command.txnId(), true);
        DepositBo deposit = deposits.getByTxnId(command.txnId(), true);
        requirePair(deposit, transaction);
        Preconditions.checkArgument(command.amount().compareTo(deposit.getPrincipal()) == 0,
                messages.get("system.deposit.completion.amount.mismatch"));
        if (transaction.getStatus() == PaymentTransactionStatus.COMPLETED
                && deposit.getStatus() == DepositStatus.PAID) {
            appendDuplicateLog(command.callbackLog());
            return result(deposit, transaction, true);
        }
        boolean active = transaction.getStatus() == PaymentTransactionStatus.IN_PROGRESS
                && deposit.getStatus() == DepositStatus.PENDING;
        boolean closed = transaction.getStatus() == PaymentTransactionStatus.CLOSED
                && deposit.getStatus() == DepositStatus.CANCELLED;
        Preconditions.checkCondition(active || closed,
                messages.get("system.deposit.state.conflict"));

        CustomerBo customer = customers.getCustomer(deposit.getCustomerId(), true);
        Preconditions.checkError(customer != null && customer.getBalance() != null,
                messages.get("system.customer.notFound"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkError(customers.completeDepositBalance(
                        customer.getId(), deposit.getCredit(), deposit.getPrincipal()),
                messages.get("system.customer.balance.update.failed"));
        appendLedger(customer.getId(), deposit.getPrincipal(), LedgerType.DEPOSIT,
                transaction.getTxnId(), before, before.add(deposit.getPrincipal()));
        if (deposit.getGift().signum() > 0) {
            BigDecimal giftBefore = before.add(deposit.getPrincipal());
            appendLedger(customer.getId(), deposit.getGift(), LedgerType.DEPOSIT_GIFT,
                    transaction.getTxnId(), giftBefore, giftBefore.add(deposit.getGift()));
        }
        referralSettlement.settle(customer, deposit.getPrincipal(), transaction.getTxnId());

        Instant completedAt = clock.instant();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setSource(command.source());
        transaction.setCompletionTime(completedAt);
        transaction.setAdminReason(command.source() == DepositCompletionSource.ADMIN
                ? command.reason() : null);
        deposit.setStatus(DepositStatus.PAID);
        deposit.setPaidTime(completedAt);
        Preconditions.checkError(transactions.updateById(transaction)
                        && deposits.updateById(deposit),
                messages.get("system.deposit.completion.failed"));
        appendCompletedLog(command.callbackLog());
        return result(deposit, transaction, false);
    }

    private void appendCompletedLog(PaymentCallbackLogBo log) {
        if (log == null) {
            return;
        }
        log.setResult(PaymentCallbackResult.COMPLETED);
        log.setMessage("COMPLETED");
        log.setHttpStatus(200);
        Preconditions.checkError(callbackLogs.append(log),
                messages.get("system.deposit.completion.failed"));
    }

    private void appendDuplicateLog(PaymentCallbackLogBo log) {
        if (log == null) {
            return;
        }
        log.setResult(PaymentCallbackResult.DUPLICATE);
        log.setMessage("DUPLICATE");
        log.setHttpStatus(200);
        Preconditions.checkError(callbackLogs.appendIndependent(log),
                messages.get("system.deposit.completion.failed"));
    }

    private void validateCommand(DepositCompletionCommand command) {
        Preconditions.checkArgument(command != null
                        && IdUtils.isValidTxnId(command.txnId())
                        && command.amount() != null
                        && command.amount().signum() > 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(command.amount())
                        && command.source() != null,
                messages.get("system.deposit.completion.invalid"));
        if (command.source() == DepositCompletionSource.ADMIN) {
            String reason = command.reason();
            Preconditions.checkArgument(StringUtils.isNotEmpty(reason)
                            && reason.codePointCount(0, reason.length()) <= 500
                            && !ClientBusinessStringRules.hasBoundaryWhitespace(reason),
                    messages.get("system.deposit.completion.reason.invalid"));
        } else {
            Preconditions.checkArgument(command.reason() == null,
                    messages.get("system.deposit.completion.invalid"));
        }
    }

    private void requirePair(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkCondition(deposit != null && transaction != null
                        && deposit.getId().equals(transaction.getDepositId()),
                messages.get("system.deposit.notFound"));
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
                deposit.getTxnId(),
                deposit.getCredit(),
                transaction.getSource(),
                transaction.getCompletionTime(),
                duplicate);
    }
}
