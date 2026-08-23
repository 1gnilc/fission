package com.gnilc.fission.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.payment.callback.CallbackProcessingResult;
import com.gnilc.fission.payment.callback.CollectionCallback;
import com.gnilc.fission.payment.callback.CollectionCallbackProcessor;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.referral.service.ReferralSettlementService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.utils.IdUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class DepositCompletionService implements CollectionCallbackProcessor {
    private final DepositRecordService depositRecordService;
    private final PaymentTransactionService paymentTransactionService;
    private final CustomerService customerService;
    private final CustomerLedgerService customerLedgerService;
    private final ReferralSettlementService referralSettlementService;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public DepositCompletionService(
            DepositRecordService depositRecordService,
            PaymentTransactionService paymentTransactionService,
            CustomerService customerService,
            CustomerLedgerService customerLedgerService,
            ReferralSettlementService referralSettlementService,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.depositRecordService = depositRecordService;
        this.paymentTransactionService = paymentTransactionService;
        this.customerService = customerService;
        this.customerLedgerService = customerLedgerService;
        this.referralSettlementService = referralSettlementService;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    @Transactional
    public CallbackProcessingResult process(CollectionCallback callback) {
        Preconditions.checkArgument(callback != null,
                i18nMessageService.get("system.deposit.completion.invalid"));
        DepositCompletionResult result = completeInternal(
                new DepositCompletionCommand(
                        callback.getTransactionNo(),
                        callback.getCollectedAmount(),
                        PaymentCompletionSource.PROVIDER,
                        null,
                        null),
                callback.getProviderTransactionNo(),
                true);
        if (result == null) {
            return CallbackProcessingResult.OUTCOME_CONFLICT;
        }
        return result.isDuplicate()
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
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                command.getTransactionNo(), true);
        DepositBo deposit = depositRecordService.getById(transaction == null
                ? null : transaction.getRefId(), true);
        requirePair(deposit, transaction);
        Preconditions.checkArgument(command.getAmount().compareTo(deposit.getPrincipal()) == 0,
                i18nMessageService.get("system.deposit.completion.amount.mismatch"));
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
                i18nMessageService.get("system.deposit.state.conflict"));
        applyProviderTransactionNo(transaction, providerTransactionNo);

        CustomerBo customer = customerService.getCustomer(deposit.getCustomerId(), true);
        Preconditions.checkError(customer != null && customer.getBalance() != null,
                i18nMessageService.get("system.customer.notFound"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkError(customerService.completeDepositBalance(
                        customer.getId(), deposit.getCredit(), deposit.getPrincipal()),
                i18nMessageService.get("system.customer.balance.update.failed"));
        appendLedger(customer.getId(), deposit.getPrincipal(), LedgerType.DEPOSIT,
                transaction.getTransactionNo(), before,
                before.add(deposit.getPrincipal()));
        if (deposit.getGift().signum() > 0) {
            BigDecimal giftBefore = before.add(deposit.getPrincipal());
            appendLedger(customer.getId(), deposit.getGift(), LedgerType.DEPOSIT_GIFT,
                    transaction.getTransactionNo(), giftBefore,
                    giftBefore.add(deposit.getGift()));
        }
        referralSettlementService.settle(customer, deposit.getPrincipal(),
                transaction.getTransactionNo());

        Instant completedAt = clock.instant();
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setCompletionSource(command.getSource());
        transaction.setCompletionAdminId(command.getAdminId());
        transaction.setCompletionTime(completedAt);
        transaction.setCompletionReason(command.getReason());
        deposit.setStatus(DepositStatus.PAID);
        deposit.setPaidTime(completedAt);
        Preconditions.checkError(paymentTransactionService.updateById(transaction)
                        && depositRecordService.updateById(deposit),
                i18nMessageService.get("system.deposit.completion.failed"));
        return result(deposit, transaction, false);
    }

    private void validateCommand(DepositCompletionCommand command) {
        Preconditions.checkArgument(command != null
                        && IdUtils.isValidTransactionNo(command.getTransactionNo())
                        && command.getAmount() != null
                        && command.getAmount().signum() > 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(command.getAmount())
                        && command.getSource() != null,
                i18nMessageService.get("system.deposit.completion.invalid"));
        if (command.getSource() == PaymentCompletionSource.ADMIN) {
            String reason = command.getReason();
            Preconditions.checkArgument(command.getAdminId() != null
                            && command.getAdminId() > 0
                            && StringUtils.isNotEmpty(reason)
                            && reason.codePointCount(0, reason.length()) <= 500
                            && !ClientBusinessStringRules.hasBoundaryWhitespace(reason),
                    i18nMessageService.get("system.deposit.completion.reason.invalid"));
        } else {
            Preconditions.checkArgument(command.getAdminId() == null
                            && command.getReason() == null,
                    i18nMessageService.get("system.deposit.completion.invalid"));
        }
    }

    private void requirePair(DepositBo deposit, PaymentTransactionBo transaction) {
        Preconditions.checkCondition(deposit != null && transaction != null
                        && transaction.getType() == PaymentTransactionType.DEPOSIT
                        && deposit.getId().equals(transaction.getRefId()),
                i18nMessageService.get("system.deposit.notFound"));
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
                i18nMessageService.get("system.deposit.state.conflict"));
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
        Preconditions.checkError(customerLedgerService.append(entry),
                i18nMessageService.get("system.deposit.completion.failed"));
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
