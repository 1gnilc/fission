package com.gnilc.fission.payment.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.service.DepositRecordService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.lottery.service.LotteryParticipationService;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.referral.service.ReferralSettlementService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import com.gnilc.fission.utils.IdUtils;
import com.gnilc.fission.withdrawal.service.WithdrawalTransferService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final CustomerBalanceMovementService balanceMovements;
    private final ReferralSettlementService referrals;
    private final LotteryParticipationService lottery;
    private final WithdrawalTransferService withdrawalTransfers;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final I18nMessageService messages;

    public PaymentSubTransactionApplication(
            PaymentSubTransactionService subTransactions,
            PaymentTransactionService transactions,
            DepositRecordService deposits,
            CustomerService customers,
            CustomerBalanceMovementService balanceMovements,
            ReferralSettlementService referrals,
            LotteryParticipationService lottery,
            @Lazy WithdrawalTransferService withdrawalTransfers,
            TransactionTemplate transactionTemplate,
            Clock clock,
            I18nMessageService messages) {
        this.subTransactions = subTransactions;
        this.transactions = transactions;
        this.deposits = deposits;
        this.customers = customers;
        this.balanceMovements = balanceMovements;
        this.referrals = referrals;
        this.lottery = lottery;
        this.withdrawalTransfers = withdrawalTransfers;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.messages = messages;
    }

    @Transactional(propagation = Propagation.NEVER)
    public PaymentSubTransactionResult apply(
            VerifiedPaymentSubTransaction command) {
        validate(command);
        if (command.getOperation() == PaymentOperation.TRANSFER) {
            return withdrawalTransfers.applyProviderOutcome(command);
        }
        return Objects.requireNonNull(transactionTemplate.execute(
                ignored -> applyCollection(command)));
    }

    private PaymentSubTransactionResult applyCollection(
            VerifiedPaymentSubTransaction command) {
        PaymentTransactionBo transaction = transactions.getByTransactionNo(
                command.getTransactionNo(), true);
        Preconditions.checkCondition(transaction != null
                        && transaction.getOperation() == command.getOperation(),
                messages.get("system.payment.subTransaction.transaction.notFound"));
        requireContract(
                transaction.getType() == PaymentTransactionType.DEPOSIT,
                "Collection Payment Transaction Type must be DEPOSIT");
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
        lottery.lockPaymentApplication();
        Long customerId = deposit.getCustomerId();
        // Serialize the acceptance timestamp with the Customer's first-payment fact.
        CustomerBo customer = customers.getCustomer(customerId, true);
        Preconditions.checkError(customer != null,
                messages.get("system.payment.subTransaction.customer.notFound"));
        PaymentSubTransactionBo subTransaction = toBo(command, amount);
        Preconditions.checkError(subTransactions.insert(subTransaction),
                messages.get("system.payment.subTransaction.save.failed"));

        String depositReference = deposit.getId().toString();
        balanceMovements.apply(
                customerId, LedgerType.DEPOSIT, amount, depositReference);
        Preconditions.checkError(customers.increaseDepositTotal(customerId, amount),
                messages.get("system.payment.subTransaction.balance.update.failed"));
        if (giftDue) {
            balanceMovements.apply(
                    customerId, LedgerType.DEPOSIT_GIFT, gift, depositReference);
        }
        if (!Boolean.TRUE.equals(customer.getEverDeposited())) {
            lottery.recordFirstDeposit(customerId, customer.getReferrerId(), subTransaction.getId(), subTransaction.getCreateTime());
        }
        referrals.settle(customer, amount, depositReference);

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

    private void validate(VerifiedPaymentSubTransaction command) {
        requireContract(command != null,
                "Payment Sub-Transaction command is missing");
        requireContract(command.getOperation() != null,
                "Payment Sub-Transaction Payment Operation is missing");
        requireContract(
                IdUtils.isValidTransactionNo(command.getTransactionNo()),
                "Payment Sub-Transaction Payment Transaction Number is invalid");
        requireContract(command.getOutcome() != null,
                "Payment Sub-Transaction Outcome is missing");
        requireContract(command.getAmount() != null
                        && command.getAmount().signum() > 0
                        && FinancialAmountRules.hasAtMostStorageScale(
                        command.getAmount()),
                "Payment Sub-Transaction Amount is invalid");
        requireContract(command.getSource() != null,
                "Payment Sub-Transaction Completion Source is missing");
        if (command.getSource() == PaymentCompletionSource.ADMIN) {
            String reason = command.getReason();
            requireContract(
                    validProviderValue(command.getProviderTransactionNo()),
                    "Provider Transaction Number is invalid");
            requireContract(command.getPaymentNo() == null,
                    "Admin completion Payment Number must be absent");
            requireContract(command.getAdminId() != null
                            && command.getAdminId() > 0,
                    "Admin completion Admin User ID is invalid");
            requireContract(reason != null
                            && !reason.isEmpty()
                            && reason.codePointCount(0, reason.length()) <= 500
                            && !ClientBusinessStringRules.hasBoundaryWhitespace(
                            reason),
                    "Admin completion reason is invalid");
        } else {
            requireContract(
                    command.getProviderTransactionNo() != null
                            && !command.getProviderTransactionNo().isBlank(),
                    "Provider Transaction Number is missing");
            requireContract(
                    validProviderValue(command.getProviderTransactionNo()),
                    "Provider Transaction Number is invalid");
            requireContract(command.getPaymentNo() != null
                            && !command.getPaymentNo().isBlank(),
                    "Payment Number is missing");
            requireContract(
                    validProviderValue(command.getPaymentNo()),
                    "Payment Number is invalid");
            requireContract(command.getAdminId() == null,
                    "Provider completion Admin User ID must be absent");
            requireContract(command.getReason() == null,
                    "Provider completion reason must be absent");
        }
        if (command.getOperation() == PaymentOperation.COLLECTION) {
            requireContract(command.getPaymentType() != null,
                    "Collection Payment Type is missing");
            requireContract(
                    command.getOutcome()
                            == PaymentSubTransactionOutcome.SUCCEEDED,
                    "Collection Payment Outcome must be SUCCEEDED");
            if (command.getSource() == PaymentCompletionSource.ADMIN) {
                requireContract(
                        command.getPaymentType()
                                == PaymentSubTransactionType.INITIAL,
                        "Admin Collection Payment Type must be INITIAL");
            }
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

    private void requireContract(boolean valid, String message) {
        if (!valid) {
            throw new PaymentChannelStrategyContractException(message);
        }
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
        requireContract(providerTransactionNo == null
                        || transaction.getProviderTransactionNo() == null
                        || transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                "Provider Transaction Number does not match Payment Transaction");
    }

    private boolean applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        if (providerTransactionNo == null) {
            return false;
        }
        requireContract(transaction.getProviderTransactionNo() == null
                        || transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                "Provider Transaction Number does not match Payment Transaction");
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return true;
        }
        return false;
    }

}
