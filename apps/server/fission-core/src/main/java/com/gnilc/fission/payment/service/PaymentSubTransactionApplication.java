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
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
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
    private final PaymentSubTransactionService paymentSubTransactionService;
    private final PaymentTransactionService paymentTransactionService;
    private final DepositRecordService depositRecordService;
    private final CustomerService customerService;
    private final CustomerBalanceMovementService customerBalanceMovementService;
    private final ReferralSettlementService referralSettlementService;
    private final WithdrawalTransferService withdrawalTransferService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public PaymentSubTransactionApplication(
            PaymentSubTransactionService paymentSubTransactionService,
            PaymentTransactionService paymentTransactionService,
            DepositRecordService depositRecordService,
            CustomerService customerService,
            CustomerBalanceMovementService customerBalanceMovementService,
            ReferralSettlementService referralSettlementService,
            @Lazy WithdrawalTransferService withdrawalTransferService,
            TransactionTemplate transactionTemplate,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.paymentSubTransactionService = paymentSubTransactionService;
        this.paymentTransactionService = paymentTransactionService;
        this.depositRecordService = depositRecordService;
        this.customerService = customerService;
        this.customerBalanceMovementService = customerBalanceMovementService;
        this.referralSettlementService = referralSettlementService;
        this.withdrawalTransferService = withdrawalTransferService;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional(propagation = Propagation.NEVER)
    public PaymentSubTransactionResult apply(
            VerifiedPaymentSubTransaction command) {
        validate(command);
        if (command.getOperation() == PaymentOperation.TRANSFER) {
            return withdrawalTransferService.applyProviderOutcome(command);
        }
        return Objects.requireNonNull(transactionTemplate.execute(
                ignored -> applyCollection(command)));
    }

    private PaymentSubTransactionResult applyCollection(
            VerifiedPaymentSubTransaction command) {
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                command.getTransactionNo(), true);
        Preconditions.checkCondition(transaction != null
                        && transaction.getOperation() == command.getOperation(),
                i18nMessageService.get("system.payment.subTransaction.transaction.notFound"));
        Preconditions.checkArgument(transaction.getType()
                        == PaymentTransactionType.DEPOSIT
                        && command.getPaymentType() != null
                        && command.getOutcome()
                        == PaymentSubTransactionOutcome.SUCCEEDED,
                i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
        if (command.getPaymentType() == PaymentSubTransactionType.REPEAT) {
            Preconditions.checkArgument(command.getPaymentNo() != null
                            && !command.getPaymentNo().isBlank(),
                    i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
        }
        requireProviderTransactionNoMatches(
                transaction, command.getProviderTransactionNo());
        PaymentSubTransactionBo existing = command.getPaymentType()
                == PaymentSubTransactionType.INITIAL
                ? paymentSubTransactionService.getInitial(command.getTransactionNo())
                : paymentSubTransactionService.getByPaymentNo(
                        command.getTransactionNo(), command.getPaymentNo());
        if (existing != null) {
            if (!same(transaction, existing, command)) {
                return result(PaymentSubTransactionStatus.CONFLICT, existing);
            }
            if (applyProviderTransactionNo(
                    transaction, command.getProviderTransactionNo())) {
                Preconditions.checkError(paymentTransactionService.updateById(transaction),
                        i18nMessageService.get("system.payment.subTransaction.save.failed"));
            }
            return result(PaymentSubTransactionStatus.DUPLICATE, existing);
        }

        DepositBo deposit = depositRecordService.getById(transaction.getRefId(), true);
        Preconditions.checkCondition(deposit != null,
                i18nMessageService.get("system.payment.subTransaction.transaction.notFound"));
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
        Preconditions.checkError(paymentSubTransactionService.insert(subTransaction),
                i18nMessageService.get("system.payment.subTransaction.save.failed"));

        Long customerId = deposit.getCustomerId();
        String depositReference = deposit.getId().toString();
        customerBalanceMovementService.apply(
                customerId, LedgerType.DEPOSIT, amount, depositReference);
        Preconditions.checkError(customerService.increaseDepositTotal(customerId, amount),
                i18nMessageService.get("system.payment.subTransaction.balance.update.failed"));
        if (giftDue) {
            customerBalanceMovementService.apply(
                    customerId, LedgerType.DEPOSIT_GIFT, gift, depositReference);
        }
        CustomerBo customer = customerService.getCustomer(customerId);
        Preconditions.checkError(customer != null,
                i18nMessageService.get("system.payment.subTransaction.customer.notFound"));
        referralSettlementService.settle(customer, amount, depositReference);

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
            Preconditions.checkError(paymentTransactionService.updateById(transaction),
                    i18nMessageService.get("system.payment.subTransaction.save.failed"));
        } else if (providerTransactionNoChanged) {
            Preconditions.checkError(paymentTransactionService.updateById(transaction),
                    i18nMessageService.get("system.payment.subTransaction.save.failed"));
        }
        Preconditions.checkError(depositRecordService.updateById(deposit),
                i18nMessageService.get("system.payment.subTransaction.save.failed"));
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
                i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
        Preconditions.checkArgument(validProviderValue(command.getPaymentNo())
                        && validProviderValue(
                                command.getProviderTransactionNo()),
                i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
        if (command.getSource() == PaymentCompletionSource.ADMIN) {
            String reason = command.getReason();
            Preconditions.checkArgument(command.getAdminId() != null
                            && command.getAdminId() > 0
                            && command.getPaymentNo() == null
                            && reason != null
                            && !reason.isEmpty()
                            && reason.codePointCount(0, reason.length()) <= 500
                            && !ClientBusinessStringRules.hasBoundaryWhitespace(reason),
                    i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
        } else {
            Preconditions.checkArgument(command.getAdminId() == null
                            && command.getReason() == null
                            && command.getProviderTransactionNo() != null
                            && !command.getProviderTransactionNo().isBlank()
                            && command.getPaymentNo() != null
                            && !command.getPaymentNo().isBlank(),
                    i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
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
                i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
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
                i18nMessageService.get("system.payment.subTransaction.callback.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return true;
        }
        return false;
    }

}
