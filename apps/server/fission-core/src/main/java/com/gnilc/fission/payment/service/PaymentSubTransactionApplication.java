package com.gnilc.fission.payment.service;

import com.gnilc.common.utils.DecimalUtils;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.StringRules;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.service.DepositRecordService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.PaymentTransactionNumbers;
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
import com.gnilc.fission.withdrawal.service.WithdrawalTransferService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/** 应用已经验证的支付结果，集中处理子交易身份、资金影响与首次完成事实。 */
@Service
public class PaymentSubTransactionApplication {
    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentSubTransactionApplication.class);
    private final PaymentSubTransactionService subTransactions;
    private final PaymentTransactionService transactions;
    private final DepositRecordService deposits;
    private final CustomerService customers;
    private final CustomerBalanceMovementService balanceMovements;
    private final ReferralSettlementService referrals;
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
        this.withdrawalTransfers = withdrawalTransfers;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.messages = messages;
    }

    /**
     * 校验已验证事实的内部组合契约，再交给对应业务流程应用结果。
     * <p>不接受调用方事务：代收由本入口开启事务；代付直接交给提现流程，避免先取得外层交易行锁。</p>
     */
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

    /**
     * 在同一事务中应用代收结果；先锁父支付交易，再处理子交易身份与充值记录。
     * <p>重复投递不重复产生资金影响；INITIAL 完成父状态，REPEAT 只追加金额且可先于 INITIAL 到达。</p>
     */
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
        // INITIAL 按父交易唯一身份识别；REPEAT 按该交易下的付款编号识别，流水业务引用不能替代此幂等判断。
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
        BigDecimal beforePaid = deposit.getPaidAmount() == null
                        ? BigDecimal.ZERO : deposit.getPaidAmount();
        // 每笔原始金额独立舍入为平台金额；原值仍保留在子交易中用于后续重复和冲突核对。
        BigDecimal amount = command.getProviderAmount().setScale(
                DecimalUtils.DEFAULT_DECIMAL_PLACES, java.math.RoundingMode.HALF_UP);
        BigDecimal afterPaid = beforePaid.add(amount);
        BigDecimal principal = deposit.getPrincipal();
        BigDecimal gift = deposit.getGift();
        // 只在累计入账首次跨过本金门槛时发赠金，本金不是收款上限。
        boolean giftDue = beforePaid.compareTo(principal) < 0
                && afterPaid.compareTo(principal) >= 0
                && gift.signum() > 0;

        boolean providerTransactionNoChanged = applyProviderTransactionNo(
                transaction, command.getProviderTransactionNo());
        PaymentSubTransactionBo subTransaction = toBo(command, amount);
        Preconditions.checkError(subTransactions.insert(subTransaction),
                messages.get("system.payment.subTransaction.save.failed"));

        Long customerId = deposit.getCustomerId();
        String depositReference = deposit.getId().toString();
        // 正数原始付款可能舍入为零；仍保留支付证据，但不写零金额流水或增加金额累计值。
        if (amount.signum() > 0) {
            balanceMovements.apply(customerId, LedgerType.DEPOSIT, amount, depositReference);
            Preconditions.checkError(customers.increaseDepositTotal(customerId, amount),
                    messages.get("system.payment.subTransaction.balance.update.failed"));
        }
        if (giftDue) {
            balanceMovements.apply(
                    customerId, LedgerType.DEPOSIT_GIFT, gift, depositReference);
        }
        CustomerBo customer = customers.getCustomer(customerId);
        Preconditions.checkError(customer != null,
                messages.get("system.payment.subTransaction.customer.notFound"));
        referrals.settle(customer, amount, depositReference);

        deposit.setPaidAmount(afterPaid);
        // 首次成功付款决定父状态，不能用是否达到赠金门槛来判定充值是否已支付。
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
                PaymentTransactionNumbers.isValidFormat(command.getTransactionNo()),
                "Payment Sub-Transaction Payment Transaction Number is invalid");
        requireContract(command.getOutcome() != null,
                "Payment Sub-Transaction Outcome is missing");
        requireContract(command.getProviderAmount() != null
                        && command.getProviderAmount().signum() > 0
                        && (DecimalUtils.hasAtMostDecimalPlaces(command.getProviderAmount(), 6) && command.getProviderAmount().precision() - command.getProviderAmount().scale() <= 17),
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
                            && !StringRules.hasEdgeWhitespace(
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
                && !StringRules.hasEdgeWhitespace(value)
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
        result.setProviderAmount(command.getProviderAmount());
        return result;
    }

    private void logConflict(
            PaymentTransactionBo transaction,
            VerifiedPaymentSubTransaction command,
            Long subTransactionId,
            String field,
            Object expected,
            Object actual) {
        LOGGER.warn("event=payment.subtransaction.conflict provider={} operation={} transactionNo={} source={} "
                + "subTransactionId={} field={} expected={} actual={}",
                transaction.getProvider(), command.getOperation(),
                PaymentErrorSanitizer.transactionNo(command.getTransactionNo()), command.getSource(),
                subTransactionId, field, expected, actual);
    }

    /**
     * 按付款身份、结果和原始 Provider 金额判断重复，不用舍入后的平台金额替代原值。
     * <p>人工首次确认没有付款编号；随后一致的 Provider 确认可作为重复处理，而非再次入账。</p>
     */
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
        boolean typeMatches = existing.getPaymentType() == command.getPaymentType();
        boolean outcomeMatches = existing.getOutcome() == command.getOutcome();
        boolean numberMatches = exactPaymentNumber || providerConfirmationAfterAdmin;
        boolean matches = typeMatches && outcomeMatches
                && existing.getProviderAmount().compareTo(command.getProviderAmount()) == 0
                && numberMatches;
        if (!typeMatches) {
            logConflict(transaction, command, existing.getId(), "paymentType",
                    existing.getPaymentType(), command.getPaymentType());
        }
        if (!outcomeMatches) {
            logConflict(transaction, command, existing.getId(), "outcome",
                    existing.getOutcome(), command.getOutcome());
        }
        if (!matches && (existing.getProviderAmount() == null
                || existing.getProviderAmount().compareTo(command.getProviderAmount()) != 0)) {
            logConflict(transaction, command, existing.getId(), "providerAmount",
                    existing.getProviderAmount(), command.getProviderAmount());
        }
        if (!numberMatches) {
            logConflict(transaction, command, existing.getId(), "paymentNo",
                    PaymentErrorSanitizer.transactionNo(existing.getPaymentNo()),
                    PaymentErrorSanitizer.transactionNo(command.getPaymentNo()));
        }
        return matches;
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
