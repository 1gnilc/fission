package com.gnilc.fission.payment.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.service.DepositRecordService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.payment.TransferAmountRules;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.referral.service.ReferralSettlementService;
import com.gnilc.fission.utils.FinancialAmountRules;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.IdUtils;
import com.gnilc.fission.withdrawal.service.WithdrawalCompletionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/** Applies one verified Payment Sub-Transaction exactly once. */
@Service
public class PaymentSubTransactionApplication {
    private final PaymentSubTransactionService subTransactions;
    private final PaymentTransactionService transactions;
    private final DepositRecordService deposits;
    private final CustomerService customers;
    private final CustomerLedgerService ledger;
    private final ReferralSettlementService referrals;
    private final WithdrawalCompletionService withdrawals;
    private final Clock clock;
    private final I18nMessageService messages;

    public PaymentSubTransactionApplication(
            PaymentSubTransactionService subTransactions,
            PaymentTransactionService transactions,
            DepositRecordService deposits,
            CustomerService customers,
            CustomerLedgerService ledger,
            ReferralSettlementService referrals,
            WithdrawalCompletionService withdrawals,
            Clock clock,
            I18nMessageService messages) {
        this.subTransactions = subTransactions;
        this.transactions = transactions;
        this.deposits = deposits;
        this.customers = customers;
        this.ledger = ledger;
        this.referrals = referrals;
        this.withdrawals = withdrawals;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional
    public PaymentSubTransactionResult apply(
            VerifiedPaymentSubTransaction command) {
        validate(command);
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                command.getTransactionNo(), true);
        Preconditions.checkCondition(transaction != null
                        && transaction.getOperation() == command.getOperation(),
                messages.get("system.payment.subTransaction.transaction.notFound"));
        return command.getOperation() == PaymentOperation.COLLECTION
                ? applyCollection(transaction, command)
                : applyTransfer(transaction, command);
    }

    private PaymentSubTransactionResult applyCollection(
            PaymentTransactionBo transaction,
            VerifiedPaymentSubTransaction command) {
        Preconditions.checkArgument(transaction.getType()
                        == PaymentTransactionType.DEPOSIT
                        && command.getPaymentType() != null
                        && command.getOutcome()
                        == PaymentSubTransactionOutcome.SUCCEEDED,
                messages.get("system.payment.subTransaction.callback.invalid"));
        if (command.getPaymentType() == PaymentSubTransactionType.REPEAT) {
            Preconditions.checkArgument(command.getPaymentNo() != null
                            && !command.getPaymentNo().isBlank(),
                    messages.get("system.payment.subTransaction.callback.invalid"));
        }
        requireProviderTransactionNoMatches(
                transaction, command.getProviderTransactionNo());
        PaymentSubTransactionBo existing = command.getPaymentType()
                == PaymentSubTransactionType.INITIAL
                ? subTransactions.getInitial(command.getTransactionNo())
                : subTransactions.getByPaymentNo(
                        command.getTransactionNo(), command.getPaymentNo());
        if (existing != null) {
            if (!same(transaction, existing, command)) {
                return result(PaymentSubTransactionStatus.CONFLICT, existing);
            }
            if (applyProviderTransactionNo(
                    transaction, command.getProviderTransactionNo())) {
                Preconditions.checkError(transactions.updateById(transaction),
                        messages.get("system.payment.subTransaction.save.failed"));
            }
            return result(PaymentSubTransactionStatus.DUPLICATE, existing);
        }

        DepositBo deposit = deposits.getById(transaction.getRefId(), true);
        Preconditions.checkCondition(deposit != null,
                messages.get("system.payment.subTransaction.transaction.notFound"));
        BigDecimal beforePaid = FinancialAmountRules.normalizeStorage(
                deposit.getPaidAmount() == null
                        ? BigDecimal.ZERO : deposit.getPaidAmount());
        BigDecimal amount = FinancialAmountRules.normalizeStorage(
                command.getAmount());
        BigDecimal afterPaid = FinancialAmountRules.normalizeStorage(
                beforePaid.add(amount));
        BigDecimal principal = FinancialAmountRules.normalizeStorage(
                deposit.getPrincipal());
        BigDecimal gift = FinancialAmountRules.normalizeStorage(
                deposit.getGift());
        boolean giftDue = beforePaid.compareTo(principal) < 0
                && afterPaid.compareTo(principal) >= 0
                && gift.signum() > 0;

        boolean providerTransactionNoChanged = applyProviderTransactionNo(
                transaction, command.getProviderTransactionNo());
        PaymentSubTransactionBo subTransaction = toBo(command, amount);
        Preconditions.checkError(subTransactions.insert(subTransaction),
                messages.get("system.payment.subTransaction.save.failed"));

        CustomerBo customer = customers.getCustomer(
                deposit.getCustomerId(), true);
        Preconditions.checkError(customer != null
                        && customer.getBalance() != null,
                messages.get("system.payment.subTransaction.customer.notFound"));
        BigDecimal balanceBefore = FinancialAmountRules.normalizeStorage(
                customer.getBalance());
        BigDecimal credit = giftDue
                ? FinancialAmountRules.normalizeStorage(amount.add(gift))
                : amount;
        Preconditions.checkError(customers.applyDepositPayment(
                        customer.getId(), credit, amount),
                messages.get("system.payment.subTransaction.balance.update.failed"));
        appendLedger(
                customer.getId(),
                amount,
                LedgerType.DEPOSIT,
                deposit.getId().toString(),
                balanceBefore,
                balanceBefore.add(amount));
        if (giftDue) {
            appendLedger(
                    customer.getId(),
                    gift,
                    LedgerType.DEPOSIT_GIFT,
                    deposit.getId().toString(),
                    balanceBefore.add(amount),
                    balanceBefore.add(credit));
        }
        referrals.settle(
                customer, amount, deposit.getId().toString());

        deposit.setPaidAmount(afterPaid);
        if (command.getPaymentType() == PaymentSubTransactionType.INITIAL) {
            Instant appliedAt = clock.instant();
            deposit.setStatus(DepositStatus.PAID);
            deposit.setPaidTime(appliedAt);
            transaction.setStatus(PaymentTransactionStatus.COMPLETED);
            transaction.setCompletionSource(command.getSource());
            transaction.setCompletionAdminId(command.getAdminId());
            transaction.setCompletionReason(command.getReason());
            transaction.setCompletionTime(appliedAt);
            Preconditions.checkError(transactions.updateById(transaction),
                    messages.get("system.payment.subTransaction.save.failed"));
        } else if (providerTransactionNoChanged) {
            Preconditions.checkError(transactions.updateById(transaction),
                    messages.get("system.payment.subTransaction.save.failed"));
        }
        Preconditions.checkError(deposits.updateById(deposit),
                messages.get("system.payment.subTransaction.save.failed"));
        return result(PaymentSubTransactionStatus.APPLIED, subTransaction);
    }

    private PaymentSubTransactionResult applyTransfer(
            PaymentTransactionBo transaction,
            VerifiedPaymentSubTransaction command) {
        Preconditions.checkArgument(transaction.getType()
                        == PaymentTransactionType.WITHDRAWAL
                        && command.getPaymentType() == null,
                messages.get("system.payment.subTransaction.callback.invalid"));
        BigDecimal transferAmount;
        try {
            transferAmount = TransferAmountRules.normalize(command.getAmount());
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.payment.subTransaction.callback.invalid"), exception);
        }
        requireProviderTransactionNoMatches(
                transaction, command.getProviderTransactionNo());
        PaymentSubTransactionBo existing =
                subTransactions.getFinalTransfer(command.getTransactionNo());
        if (existing != null) {
            if (!same(transaction, existing, command)) {
                return result(PaymentSubTransactionStatus.CONFLICT, existing);
            }
            if (applyProviderTransactionNo(
                    transaction, command.getProviderTransactionNo())) {
                Preconditions.checkError(transactions.updateById(transaction),
                        messages.get("system.payment.subTransaction.save.failed"));
            }
            return result(PaymentSubTransactionStatus.DUPLICATE, existing);
        }
        PaymentSubTransactionStatus result = withdrawals.apply(command);
        if (result != PaymentSubTransactionStatus.APPLIED) {
            return new PaymentSubTransactionResult(
                    PaymentSubTransactionStatus.CONFLICT, null);
        }
        PaymentSubTransactionBo subTransaction = toBo(
                command,
                transferAmount);
        Preconditions.checkError(subTransactions.insert(subTransaction),
                messages.get("system.payment.subTransaction.save.failed"));
        return result(PaymentSubTransactionStatus.APPLIED, subTransaction);
    }

    private void validate(VerifiedPaymentSubTransaction command) {
        Preconditions.checkArgument(command != null
                        && command.getOperation() != null
                        && IdUtils.isValidTransactionNo(
                                command.getTransactionNo())
                        && command.getOutcome() != null
                        && command.getAmount() != null
                        && command.getAmount().signum() > 0
                        && FinancialAmountRules.hasAtMostStorageScale(
                                command.getAmount())
                        && command.getSource() != null,
                messages.get("system.payment.subTransaction.callback.invalid"));
        Preconditions.checkArgument(validProviderValue(command.getPaymentNo())
                        && validProviderValue(
                                command.getProviderTransactionNo()),
                messages.get("system.payment.subTransaction.callback.invalid"));
        if (command.getSource() == PaymentCompletionSource.ADMIN) {
            String reason = command.getReason();
            Preconditions.checkArgument(command.getAdminId() != null
                            && command.getAdminId() > 0
                            && command.getPaymentNo() == null
                            && reason != null
                            && !reason.isEmpty()
                            && reason.codePointCount(0, reason.length()) <= 500
                            && !ClientBusinessStringRules.hasBoundaryWhitespace(reason),
                    messages.get("system.payment.subTransaction.callback.invalid"));
        } else {
            Preconditions.checkArgument(command.getAdminId() == null
                            && command.getReason() == null
                            && command.getProviderTransactionNo() != null
                            && !command.getProviderTransactionNo().isBlank()
                            && command.getPaymentNo() != null
                            && !command.getPaymentNo().isBlank(),
                    messages.get("system.payment.subTransaction.callback.invalid"));
        }
    }

    private boolean validProviderValue(String value) {
        return value == null
                || !value.isEmpty()
                && value.codePointCount(0, value.length()) <= 191
                && !ClientBusinessStringRules.hasBoundaryWhitespace(value)
                && value.codePoints().noneMatch(codePoint -> {
                    int type = Character.getType(codePoint);
                    return type == Character.CONTROL
                            || type == Character.FORMAT;
                });
    }

    private PaymentSubTransactionResult result(
            PaymentSubTransactionStatus status,
            PaymentSubTransactionBo subTransaction) {
        return new PaymentSubTransactionResult(
                status, subTransaction == null ? null : subTransaction.getId());
    }

    private PaymentSubTransactionBo toBo(
            VerifiedPaymentSubTransaction command,
            BigDecimal amount) {
        PaymentSubTransactionBo result = new PaymentSubTransactionBo();
        result.setTransactionNo(command.getTransactionNo());
        result.setPaymentType(command.getPaymentType());
        result.setOutcome(command.getOutcome());
        result.setPaymentNo(command.getPaymentNo());
        result.setAmount(amount);
        return result;
    }

    private boolean same(
            PaymentTransactionBo transaction,
            PaymentSubTransactionBo existing,
            VerifiedPaymentSubTransaction command) {
        boolean exactPaymentNumber = Objects.equals(
                existing.getPaymentNo(), command.getPaymentNo());
        boolean providerConfirmationAfterAdmin = existing.getPaymentNo() == null
                && transaction.getCompletionSource()
                == PaymentCompletionSource.ADMIN
                && command.getSource() == PaymentCompletionSource.PROVIDER;
        return existing.getPaymentType() == command.getPaymentType()
                && existing.getOutcome() == command.getOutcome()
                && existing.getAmount().compareTo(command.getAmount()) == 0
                && (exactPaymentNumber || providerConfirmationAfterAdmin);
    }

    private void requireProviderTransactionNoMatches(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        Preconditions.checkArgument(providerTransactionNo == null
                        || transaction.getProviderTransactionNo() == null
                        || transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                messages.get("system.payment.subTransaction.callback.invalid"));
    }

    private boolean applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        if (providerTransactionNo == null) {
            return false;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo() == null
                        || transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                messages.get("system.payment.subTransaction.callback.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return true;
        }
        return false;
    }

    private void appendLedger(
            Long customerId,
            BigDecimal amount,
            LedgerType type,
            String reference,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter) {
        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customerId);
        entry.setAmount(FinancialAmountRules.normalizeStorage(amount));
        entry.setDirection(LedgerDirection.INCOME);
        entry.setType(type);
        entry.setRef(reference);
        entry.setBalanceBefore(FinancialAmountRules.normalizeStorage(
                balanceBefore));
        entry.setBalanceAfter(FinancialAmountRules.normalizeStorage(
                balanceAfter));
        Preconditions.checkError(ledger.append(entry),
                messages.get("system.payment.subTransaction.ledger.save.failed"));
    }

}
