package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.utils.DecimalUtils;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.PaymentTransactionNumbers;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionService;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalRecipientChangeLogBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** 维护一笔提现的顺序代付尝试、最终支付结果及受控收款人变更；所有已存在的双记录锁遵循交易在前的顺序。 */
@Service
public class WithdrawalTransferService {
    private static final Logger LOGGER = LoggerFactory.getLogger(WithdrawalTransferService.class);
    private final WithdrawalDao withdrawalDao;
    private final PaymentBankService paymentBanks;
    private final PaymentChannelService paymentChannels;
    private final PaymentSubTransactionService paymentSubTransactions;
    private final PaymentTransactionService paymentTransactions;
    private final ProviderCallbackUrlFactory callbackUrls;
    private final WithdrawalReleaseService withdrawalRelease;
    private final WithdrawalRecordService withdrawalRecords;
    private final WithdrawalRecipientChangeLogService recipientChangeLogs;
    private final CustomerService customers;
    private final Clock clock;
    private final I18nMessageService messages;

    public WithdrawalTransferService(
            WithdrawalDao withdrawalDao,
            PaymentBankService paymentBanks,
            PaymentChannelService paymentChannels,
            PaymentSubTransactionService paymentSubTransactions,
            PaymentTransactionService paymentTransactions,
            ProviderCallbackUrlFactory callbackUrls,
            WithdrawalReleaseService withdrawalRelease,
            WithdrawalRecordService withdrawalRecords,
            WithdrawalRecipientChangeLogService recipientChangeLogs,
            CustomerService customers,
            Clock clock,
            I18nMessageService messages) {
        this.withdrawalDao = withdrawalDao;
        this.paymentBanks = paymentBanks;
        this.paymentChannels = paymentChannels;
        this.paymentSubTransactions = paymentSubTransactions;
        this.paymentTransactions = paymentTransactions;
        this.callbackUrls = callbackUrls;
        this.withdrawalRelease = withdrawalRelease;
        this.withdrawalRecords = withdrawalRecords;
        this.recipientChangeLogs = recipientChangeLogs;
        this.customers = customers;
        this.clock = clock;
        this.messages = messages;
    }

    /**
     * 锁定提现后创建下一次代付尝试，并原子转入 TRANSFER_INITIATING。
     * <p>仅允许已审核或等待重试且没有活动尝试的提现；新尝试冻结通道执行事实和银行路由，生成新的交易号。
     * 此路径只锁提现并新建交易，不反向锁定已有尝试。</p>
     */
    @Transactional
    public AttemptHandle createAttempt(
            Long withdrawalId, Long paymentChannelId) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0,
                messages.get("system.withdrawal.notFound"));
        Preconditions.checkArgument(paymentChannelId != null
                        && paymentChannelId > 0,
                messages.get(
                        "system.withdrawal.transfer.channel.unavailable"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(withdrawalId);
        Preconditions.checkCondition(withdrawal != null
                        && isAttemptCreationStatus(withdrawal.getStatus()),
                messages.get("system.withdrawal.state.changed"));
        Preconditions.checkCondition(
                paymentTransactions.getActiveTransfer(withdrawalId, false) == null,
                messages.get("system.withdrawal.state.changed"));
        requireLatestAttemptPermitsCreation(withdrawal);

        PaymentChannelBo channel = paymentChannels.getEnabled(paymentChannelId);
        Preconditions.checkCondition(channel != null,
                messages.get(
                        "system.withdrawal.transfer.channel.unavailable"));
        PaymentBankRouting routing = paymentBanks.requireRouting(
                withdrawal.getPaymentBankId());
        Preconditions.checkCondition(routing.supports(channel.getProvider()),
                messages.get(
                        "system.withdrawal.transfer.channel.unavailable"));
        PaymentTransactionBo transaction = buildTransaction(
                withdrawal,
                channel,
                routing.requireProviderBankCode(channel.getProvider()));
        requireInvocationRequest(withdrawal, transaction);
        saveCreatedAttempt(transaction);
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        withdrawalId,
                        withdrawal.getStatus(),
                        WithdrawalStatus.TRANSFER_INITIATING,
                        null,
                        null,
                        null) == 1,
                messages.get("system.withdrawal.state.changed"));
        return new AttemptHandle(transaction.getTransactionNo());
    }

    /** 只恢复管理员明确指向、仍在发起中的同一尝试；复用原交易号，不重新选择最新尝试或新建交易。 */
    @Transactional
    public AttemptHandle resumeAttempt(Long withdrawalId, String expectedTransactionNo) {
        LockedAttempt attempt = lockExpectedAttempt(withdrawalId, expectedTransactionNo);
        Preconditions.checkCondition(isInitiating(
                        attempt.getWithdrawal(), attempt.getTransaction()),
                messages.get("system.withdrawal.state.changed"));
        return new AttemptHandle(expectedTransactionNo);
    }

    /** 读取指定尝试的执行事实；调用方在此只读事务结束后才执行 Provider 外呼。 */
    @Transactional(readOnly = true)
    public PreparedTransfer prepareInvocation(AttemptHandle handle) {
        String transactionNo = requireTransactionNo(handle);
        PaymentTransactionBo transaction = paymentTransactions
                .getByTransactionNo(transactionNo, false);
        WithdrawalBo withdrawal = transaction == null
                || transaction.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawalDao.selectById(transaction.getRefId());
        Preconditions.checkCondition(isInitiating(withdrawal, transaction),
                messages.get("system.withdrawal.state.changed"));
        return new PreparedTransfer(
                transaction.getProvider(),
                requireInvocationRequest(withdrawal, transaction));
    }

    /** 仅给仍在发起中的尝试保留诊断；不确定结果不结束尝试、不释放提现资金。 */
    @Transactional
    public void recordUncertain(AttemptHandle handle, String errorMessage) {
        LockedAttempt attempt = lockAttempt(handle);
        Preconditions.checkCondition(isInitiating(
                        attempt.getWithdrawal(), attempt.getTransaction()),
                messages.get("system.withdrawal.state.changed"));
        attempt.getTransaction().setErrorMsg(PaymentErrorSanitizer.sanitize(
                errorMessage, "Transfer initiation result is uncertain."));
        saveInitiationFact(attempt.getTransaction());
    }

    /**
     * 记录 Provider 可信受理，并在仍为发起中时推进到 TRANSFERRING。
     * <p>已受理时允许相同事实重复；最终回调先到时只核对或补齐 Provider 编号，不能把终态退回转账中。</p>
     */
    @Transactional
    public void recordAccepted(
            AttemptHandle handle,
            TransferInitiationResult result) {
        Preconditions.checkArgument(result != null,
                messages.get("system.withdrawal.transfer.result.invalid"));
        LockedAttempt attempt = lockAttempt(handle);
        if (isInitiating(attempt.getWithdrawal(), attempt.getTransaction())) {
            applyProviderTransactionNo(
                    attempt.getTransaction(), result.getProviderTransactionNo());
            attempt.getTransaction().setErrorMsg(null);
            saveInitiationFact(attempt.getTransaction());
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            attempt.getWithdrawal().getId(),
                            WithdrawalStatus.TRANSFER_INITIATING,
                            WithdrawalStatus.TRANSFERRING,
                            null,
                            null,
                            null) == 1,
                    messages.get("system.withdrawal.state.changed"));
            return;
        }
        if (isAcknowledged(
                attempt.getWithdrawal(), attempt.getTransaction())) {
            if (applyProviderTransactionNo(
                    attempt.getTransaction(), result.getProviderTransactionNo())) {
                saveInitiationFact(attempt.getTransaction());
            }
            return;
        }
        PaymentSubTransactionBo finalResult =
                paymentSubTransactions.getFinalTransfer(
                        attempt.getTransaction().getTransactionNo());
        Preconditions.checkCondition(finalResult != null
                        && (attempt.getTransaction().getStatus()
                        == PaymentTransactionStatus.COMPLETED
                        || attempt.getTransaction().getStatus()
                        == PaymentTransactionStatus.FAILED),
                messages.get("system.withdrawal.state.changed"));
        if (applyProviderTransactionNo(
                attempt.getTransaction(), result.getProviderTransactionNo())) {
            saveInitiationFact(attempt.getTransaction());
        }
    }

    /** 记录可信拒绝并结束本次尝试；提现继续等待重试，不在此释放资金。 */
    @Transactional
    public void recordRejected(AttemptHandle handle, String errorMessage) {
        recordFailedAttempt(handle, errorMessage);
    }

    /** 结束首次调用已证明未发送的尝试；是否允许使用该分类由外呼编排根据尝试历史约束。 */
    @Transactional
    public void recordDefinitelyNotSent(
            AttemptHandle handle,
            String errorMessage) {
        recordFailedAttempt(handle, errorMessage);
    }

    /** 管理员确认指定尝试已受理，重复确认同一受理状态可成功；此操作不确认最终到账，也不创建最终支付证据。 */
    @Transactional
    public void acknowledge(
            Long withdrawalId,
            String expectedTransactionNo) {
        LockedAttempt attempt = lockExpectedAttempt(withdrawalId, expectedTransactionNo);
        Preconditions.checkCondition(attempt.getTransaction().getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS
                        && (attempt.getWithdrawal().getStatus()
                        == WithdrawalStatus.TRANSFER_INITIATING
                        || attempt.getWithdrawal().getStatus()
                        == WithdrawalStatus.TRANSFERRING),
                messages.get("system.withdrawal.state.changed"));
        if (attempt.getWithdrawal().getStatus()
                == WithdrawalStatus.TRANSFER_INITIATING) {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawalId,
                            WithdrawalStatus.TRANSFER_INITIATING,
                            WithdrawalStatus.TRANSFERRING,
                            null,
                            null,
                            null) == 1,
                    messages.get("system.withdrawal.state.changed"));
        }
    }

    /**
     * 最终终止等待重试的提现，在已锁定事务中一次性释放申请全额。
     * <p>相同原因的重复终止不再退款；不同后续原因被拒绝，首次终止原因保持不变。</p>
     */
    @Transactional
    public void terminate(Long withdrawalId, String reason) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0,
                messages.get("system.withdrawal.notFound"));
        Preconditions.checkArgument(reason != null && !reason.isEmpty(),
                messages.get(
                        "system.withdrawal.termination.reason.invalid"));
        PaymentTransactionBo candidate = paymentTransactions.getLatestTransfer(
                withdrawalId, false);
        Preconditions.checkCondition(candidate != null,
                messages.get("system.withdrawal.state.changed"));
        LockedAttempt attempt = lockAttempt(candidate.getTransactionNo());
        WithdrawalBo withdrawal = attempt.getWithdrawal();
        Preconditions.checkCondition(withdrawalId.equals(withdrawal.getId())
                        && attempt.getTransaction().getStatus()
                        == PaymentTransactionStatus.FAILED,
                messages.get("system.withdrawal.state.changed"));
        if (withdrawal.getStatus() == WithdrawalStatus.TRANSFER_FAILED) {
            Preconditions.checkCondition(reason.equals(
                            withdrawal.getTerminationReason()),
                    messages.get("system.withdrawal.state.changed"));
            return;
        }
        Preconditions.checkCondition(withdrawal.getStatus()
                        == WithdrawalStatus.TRANSFER_RETRY_PENDING,
                messages.get("system.withdrawal.state.changed"));
        withdrawalRelease.release(withdrawal);
        Preconditions.checkCondition(withdrawalDao.terminate(
                        withdrawalId, reason) == 1,
                messages.get("system.withdrawal.state.changed"));
    }

    /**
     * 仅在允许的提现状态下变更本笔收款资料，并在同一事务追加完整前后值证据。
     * <p>已有失败尝试时先按交易、提现顺序加锁；尚无尝试时只锁提现。相同值的已接受操作也留审计，
     * 不修改客户保存账户，也不允许改动活动尝试的收款人。</p>
     */
    @Transactional
    public void replaceRecipient(
            Long withdrawalId,
            Long paymentBankId,
            String accountHolder,
            String accountNumber,
            String reason,
            Long adminId) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0,
                messages.get("system.withdrawal.notFound"));
        Preconditions.checkArgument(paymentBankId != null && paymentBankId > 0,
                messages.get(
                        "system.withdrawal.recipient.paymentBank.required"));
        if (adminId == null || adminId <= 0) {
            throw new IllegalStateException("Current Admin User is missing");
        }
        WithdrawalBo observed = withdrawalDao.selectById(withdrawalId);
        Preconditions.checkCondition(observed != null
                        && canReplaceRecipient(observed.getStatus()),
                messages.get("system.withdrawal.state.changed"));
        WithdrawalBo withdrawal;
        if (observed.getStatus() == WithdrawalStatus.TRANSFER_RETRY_PENDING) {
            PaymentTransactionBo latest = paymentTransactions.getLatestTransfer(
                    withdrawalId, false);
            Preconditions.checkCondition(latest != null,
                    messages.get("system.withdrawal.state.changed"));
            LockedAttempt attempt = lockAttempt(latest.getTransactionNo());
            withdrawal = attempt.getWithdrawal();
            Preconditions.checkCondition(attempt.getTransaction().getStatus()
                            == PaymentTransactionStatus.FAILED
                            && withdrawal.getStatus()
                            == WithdrawalStatus.TRANSFER_RETRY_PENDING,
                    messages.get("system.withdrawal.state.changed"));
        } else {
            withdrawal = withdrawalDao.selectByIdForUpdate(withdrawalId);
            Preconditions.checkCondition(withdrawal != null
                            && withdrawal.getStatus() == observed.getStatus()
                            && (withdrawal.getStatus() == WithdrawalStatus.PENDING
                            || withdrawal.getStatus()
                            == WithdrawalStatus.APPROVED)
                            && paymentTransactions.getLatestTransfer(
                            withdrawalId, false) == null,
                    messages.get("system.withdrawal.state.changed"));
        }
        PaymentBankBo bank = paymentBanks.getEnabled(paymentBankId);
        Preconditions.checkCondition(bank != null,
                messages.get("system.payment.bank.unavailable"));
        WithdrawalRecipientChangeLogBo change = recipientChange(
                withdrawal,
                bank,
                accountHolder,
                accountNumber,
                reason,
                adminId);
        withdrawal.setPaymentBankId(bank.getId());
        withdrawal.setBankName(bank.getName());
        withdrawal.setAccountHolder(accountHolder);
        withdrawal.setAccountNumber(accountNumber);
        replaceRecipientSnapshot(withdrawal);
        appendRecipientEvidence(change);
    }

    /** 在提现事务中应用已经验证并绑定的 Provider 最终结果；与人工对账共用结果身份及资金状态规则。 */
    @Transactional
    public PaymentSubTransactionResult applyProviderOutcome(
            VerifiedPaymentSubTransaction command) {
        requireProviderOutcome(command != null,
                "Transfer outcome command is missing");
        requireProviderOutcome(
                command.getOperation() == PaymentOperation.TRANSFER,
                "Transfer outcome Payment Operation must be TRANSFER");
        requireProviderOutcome(command.getPaymentType() == null,
                "Transfer outcome Payment Type must be absent");
        requireProviderOutcome(command.getOutcome() != null,
                "Transfer outcome is missing");
        requireProviderOutcome(command.getProviderAmount() != null,
                "Transfer outcome Amount is missing");
        requireProviderOutcome(
                command.getSource() == PaymentCompletionSource.PROVIDER,
                "Transfer outcome Completion Source must be PROVIDER");
        requireProviderOutcome(command.getProviderTransactionNo() != null
                        && !command.getProviderTransactionNo().isBlank(),
                "Transfer outcome Provider Transaction Number is missing");
        requireProviderOutcome(command.getPaymentNo() != null
                        && !command.getPaymentNo().isBlank(),
                "Transfer outcome Payment Number is missing");
        return applyFinalOutcome(
                lockAttempt(command.getTransactionNo()), command);
    }

    private void requireProviderOutcome(boolean valid, String message) {
        if (!valid) {
            throw new PaymentChannelStrategyContractException(message);
        }
    }

    /** 将管理员对指定尝试的确认转换为最终结果事实；使用观察到的交易号并保留人工审计身份。 */
    @Transactional
    public PaymentSubTransactionResult reconcileOutcome(
            Long withdrawalId,
            String expectedTransactionNo,
            PaymentSubTransactionOutcome outcome,
            Long adminId,
            String reason) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0
                        && outcome != null
                        && adminId != null && adminId > 0,
                messages.get(
                        "system.withdrawal.transfer.reconciliation.invalid"));
        LockedAttempt attempt = lockExpectedAttempt(withdrawalId, expectedTransactionNo);
        PaymentTransactionBo transaction = attempt.getTransaction();
        return applyFinalOutcome(
                attempt,
                new VerifiedPaymentSubTransaction(
                        PaymentOperation.TRANSFER,
                        transaction.getTransactionNo(),
                        null,
                        outcome,
                        transaction.getProviderTransactionNo(),
                        null,
                        transaction.getAmount(),
                        PaymentCompletionSource.ADMIN,
                        adminId,
                        reason));
    }

    /**
     * 在已锁定的尝试上核对重复或冲突，并原子应用最终支付事实。
     * <p>成功增加客户累计提现申请全额；失败仅结束本次尝试并进入等待重试，仍保留资金占用。
     * 最终子交易、业务状态、交易状态及人工证据必须共同提交或回滚。</p>
     */
    private PaymentSubTransactionResult applyFinalOutcome(
            LockedAttempt attempt,
            VerifiedPaymentSubTransaction command) {
        PaymentTransactionBo transaction = attempt.getTransaction();
        WithdrawalBo withdrawal = attempt.getWithdrawal();
        BigDecimal amount = command.getProviderAmount();
        try {
            if (amount == null || amount.signum() <= 0
                    || !DecimalUtils.hasAtMostDecimalPlaces(amount, 0)
                    || amount.precision() - amount.scale() > 17) {
                throw new IllegalArgumentException(
                        "Transfer amount must be a positive integer");
            }
        } catch (IllegalArgumentException exception) {
            throw invalidFinalOutcome(
                    command, "Transfer outcome Amount is invalid", exception);
        }
        if (transaction.getType() != PaymentTransactionType.WITHDRAWAL) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Payment Transaction Type must be WITHDRAWAL",
                    null);
        }
        if (transaction.getOperation() != PaymentOperation.TRANSFER) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Payment Operation must be TRANSFER",
                    null);
        }
        if (!withdrawal.getId().equals(transaction.getRefId())) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Payment Transaction does not belong to the Withdrawal",
                    null);
        }
        PaymentSubTransactionBo existing =
                paymentSubTransactions.getFinalTransfer(
                        transaction.getTransactionNo());
        if (!providerTransactionNoMatches(
                transaction, command.getProviderTransactionNo())) {
            logConflict(transaction, command, existing == null ? null : existing.getId(), "providerTransactionNo",
                    PaymentErrorSanitizer.transactionNo(transaction.getProviderTransactionNo()),
                    PaymentErrorSanitizer.transactionNo(command.getProviderTransactionNo()));
            return paymentResult(PaymentSubTransactionStatus.CONFLICT, existing);
        }
        // 已有最终结果先走重复或冲突判定；人工确认后的匹配通知只能补齐 Provider 编号，不能覆盖首次审计或重复累计。
        if (existing != null) {
            if (!sameFinalOutcome(transaction, existing, command)) {
                return paymentResult(
                        PaymentSubTransactionStatus.CONFLICT, existing);
            }
            if (command.getProviderTransactionNo() != null
                    && applyProviderTransactionNo(
                    transaction, command.getProviderTransactionNo())) {
                saveProviderConfirmation(transaction);
            }
            return paymentResult(
                    PaymentSubTransactionStatus.DUPLICATE, existing);
        }
        if (transaction.getAmount() == null) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Payment Transaction Amount is missing",
                    null);
        }
        if (withdrawal.getNetAmount() == null) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Withdrawal Net Amount is missing",
                    null);
        }
        if (amount.compareTo(transaction.getAmount()) != 0) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Amount does not match the Payment Transaction",
                    null);
        }
        if (amount.compareTo(withdrawal.getNetAmount()) != 0) {
            throw invalidFinalOutcome(
                    command,
                    "Transfer outcome Amount does not match the Withdrawal Net Amount",
                    null);
        }
        if (transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS
                || !isActiveWithdrawal(withdrawal.getStatus())) {
            if (transaction.getStatus() != PaymentTransactionStatus.IN_PROGRESS) {
                logConflict(transaction, command, null, "paymentTransactionStatus",
                        PaymentTransactionStatus.IN_PROGRESS, transaction.getStatus());
            }
            if (!isActiveWithdrawal(withdrawal.getStatus())) {
                logConflict(transaction, command, null, "withdrawalStatus",
                        "TRANSFER_INITIATING|TRANSFERRING", withdrawal.getStatus());
            }
            return paymentResult(PaymentSubTransactionStatus.CONFLICT, null);
        }

        if (command.getProviderTransactionNo() != null) {
            applyProviderTransactionNo(
                    transaction, command.getProviderTransactionNo());
        }
        PaymentSubTransactionBo subTransaction = new PaymentSubTransactionBo();
        subTransaction.setTransactionNo(transaction.getTransactionNo());
        subTransaction.setPaymentType(null);
        subTransaction.setOutcome(command.getOutcome());
        subTransaction.setPaymentNo(command.getPaymentNo());
        subTransaction.setAmount(amount);
        subTransaction.setProviderAmount(command.getProviderAmount());
        insertFinalOutcome(subTransaction);

        Instant completedAt = clock.instant();
        WithdrawalStatus expected = withdrawal.getStatus();
        if (command.getOutcome() == PaymentSubTransactionOutcome.SUCCEEDED) {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawal.getId(),
                            expected,
                            WithdrawalStatus.PAID,
                            null,
                            completedAt,
                            null) == 1,
                    messages.get("system.withdrawal.state.changed"));
            Preconditions.checkError(customers.increaseWithdrawTotal(
                            withdrawal.getCustomerId(), withdrawal.getAmount()),
                    messages.get("system.withdrawal.total.update.failed"));
            transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        } else {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawal.getId(),
                            expected,
                            WithdrawalStatus.TRANSFER_RETRY_PENDING,
                            null,
                            null,
                            null) == 1,
                    messages.get("system.withdrawal.state.changed"));
            transaction.setStatus(PaymentTransactionStatus.FAILED);
        }
        transaction.setCompletionSource(command.getSource());
        transaction.setCompletionAdminId(command.getAdminId());
        transaction.setCompletionTime(completedAt);
        transaction.setCompletionReason(command.getReason());
        saveCompletedAttempt(transaction);
        return paymentResult(PaymentSubTransactionStatus.APPLIED, subTransaction);
    }

    private InvalidArgumentException invalidFinalOutcome(
            VerifiedPaymentSubTransaction command,
            String diagnostic,
            Throwable cause) {
        String messageKey = command.getSource() == PaymentCompletionSource.ADMIN
                ? "system.withdrawal.transfer.reconciliation.invalid"
                : "system.payment.subTransaction.callback.invalid";
        IllegalStateException preciseCause = cause == null
                ? new IllegalStateException(diagnostic)
                : new IllegalStateException(diagnostic, cause);
        return new InvalidArgumentException(
                messages.get(messageKey), preciseCause);
    }

    private void saveCreatedAttempt(PaymentTransactionBo transaction) {
        Preconditions.checkError(paymentTransactions.save(transaction),
                messages.get("system.withdrawal.transfer.claim.failed"));
    }

    private void saveInitiationFact(PaymentTransactionBo transaction) {
        Preconditions.checkError(paymentTransactions.updateById(transaction),
                messages.get("system.withdrawal.transfer.result.failed"));
    }

    private void replaceRecipientSnapshot(WithdrawalBo withdrawal) {
        Preconditions.checkError(withdrawalRecords.updateById(withdrawal),
                messages.get("system.withdrawal.recipient.update.failed"));
    }

    private void appendRecipientEvidence(
            WithdrawalRecipientChangeLogBo change) {
        Preconditions.checkError(recipientChangeLogs.save(change),
                messages.get("system.withdrawal.recipient.update.failed"));
    }

    private void saveProviderConfirmation(PaymentTransactionBo transaction) {
        Preconditions.checkError(paymentTransactions.updateById(transaction),
                messages.get("system.payment.subTransaction.save.failed"));
    }

    private void insertFinalOutcome(
            PaymentSubTransactionBo subTransaction) {
        Preconditions.checkError(paymentSubTransactions.insert(subTransaction),
                messages.get("system.payment.subTransaction.save.failed"));
    }

    private void saveCompletedAttempt(PaymentTransactionBo transaction) {
        Preconditions.checkError(paymentTransactions.updateById(transaction),
                messages.get("system.withdrawal.transfer.complete.failed"));
    }

    private boolean isActiveWithdrawal(WithdrawalStatus status) {
        return status == WithdrawalStatus.TRANSFER_INITIATING
                || status == WithdrawalStatus.TRANSFERRING;
    }

    private boolean providerTransactionNoMatches(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        return providerTransactionNo == null
                || transaction.getProviderTransactionNo() == null
                || transaction.getProviderTransactionNo().equals(
                providerTransactionNo);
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

    private boolean sameFinalOutcome(
            PaymentTransactionBo transaction,
            PaymentSubTransactionBo existing,
            VerifiedPaymentSubTransaction command) {
        boolean exactPaymentNumber = Objects.equals(
                existing.getPaymentNo(), command.getPaymentNo());
        boolean providerConfirmationAfterAdmin = existing.getPaymentNo() == null
                && transaction.getCompletionSource()
                == PaymentCompletionSource.ADMIN
                && command.getSource() == PaymentCompletionSource.PROVIDER;
        boolean typeMatches = existing.getPaymentType() == null;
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

    private PaymentSubTransactionResult paymentResult(
            PaymentSubTransactionStatus status,
            PaymentSubTransactionBo subTransaction) {
        return new PaymentSubTransactionResult(
                status,
                subTransaction == null ? null : subTransaction.getId());
    }

    private boolean canReplaceRecipient(WithdrawalStatus status) {
        return status == WithdrawalStatus.PENDING
                || status == WithdrawalStatus.APPROVED
                || status == WithdrawalStatus.TRANSFER_RETRY_PENDING;
    }

    private WithdrawalRecipientChangeLogBo recipientChange(
            WithdrawalBo withdrawal,
            PaymentBankBo bank,
            String accountHolder,
            String accountNumber,
            String reason,
            Long adminId) {
        WithdrawalRecipientChangeLogBo change =
                new WithdrawalRecipientChangeLogBo();
        change.setCreateTime(clock.instant());
        change.setWithdrawalId(withdrawal.getId());
        change.setCustomerId(withdrawal.getCustomerId());
        change.setAdminId(adminId);
        change.setReason(reason);
        change.setBeforePaymentBankId(withdrawal.getPaymentBankId());
        change.setBeforeBankName(withdrawal.getBankName());
        change.setBeforeAccountHolder(withdrawal.getAccountHolder());
        change.setBeforeAccountNumber(withdrawal.getAccountNumber());
        change.setAfterPaymentBankId(bank.getId());
        change.setAfterBankName(bank.getName());
        change.setAfterAccountHolder(accountHolder);
        change.setAfterAccountNumber(accountNumber);
        return change;
    }

    /** 结束发起阶段已经确定失败的本次尝试；没有应用最终子交易，因此不伪造 completion_* 证据，也不退款。 */
    private void recordFailedAttempt(
            AttemptHandle handle,
            String errorMessage) {
        LockedAttempt attempt = lockAttempt(handle);
        Preconditions.checkCondition(isInitiating(
                        attempt.getWithdrawal(), attempt.getTransaction()),
                messages.get("system.withdrawal.state.changed"));
        attempt.getTransaction().setStatus(PaymentTransactionStatus.FAILED);
        attempt.getTransaction().setErrorMsg(PaymentErrorSanitizer.sanitize(
                errorMessage, "Transfer initiation failed."));
        saveInitiationFact(attempt.getTransaction());
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        attempt.getWithdrawal().getId(),
                        WithdrawalStatus.TRANSFER_INITIATING,
                        WithdrawalStatus.TRANSFER_RETRY_PENDING,
                        null,
                        null,
                        null) == 1,
                messages.get("system.withdrawal.state.changed"));
    }

    private boolean isAttemptCreationStatus(WithdrawalStatus status) {
        return status == WithdrawalStatus.APPROVED
                || status == WithdrawalStatus.TRANSFER_RETRY_PENDING;
    }

    private boolean isInitiating(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction) {
        return withdrawal != null
                && transaction != null
                && transaction.getType() == PaymentTransactionType.WITHDRAWAL
                && transaction.getOperation() == PaymentOperation.TRANSFER
                && withdrawal.getId().equals(transaction.getRefId())
                && withdrawal.getStatus() == WithdrawalStatus.TRANSFER_INITIATING
                && transaction.getStatus() == PaymentTransactionStatus.IN_PROGRESS;
    }

    private boolean isAcknowledged(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction) {
        return withdrawal != null
                && transaction != null
                && withdrawal.getStatus() == WithdrawalStatus.TRANSFERRING
                && transaction.getStatus() == PaymentTransactionStatus.IN_PROGRESS;
    }

    private boolean applyProviderTransactionNo(
            PaymentTransactionBo transaction,
            String providerTransactionNo) {
        Preconditions.checkArgument(providerTransactionNo != null
                        && !providerTransactionNo.isBlank(),
                messages.get("system.withdrawal.transfer.result.invalid"));
        if (transaction.getProviderTransactionNo() == null) {
            transaction.setProviderTransactionNo(providerTransactionNo);
            return true;
        }
        Preconditions.checkArgument(transaction.getProviderTransactionNo().equals(
                        providerTransactionNo),
                messages.get("system.withdrawal.transfer.result.invalid"));
        return false;
    }

    private LockedAttempt lockAttempt(AttemptHandle handle) {
        String transactionNo = requireTransactionNo(handle);
        return lockAttempt(transactionNo);
    }

    /** 按命令给定的确切交易号锁定尝试，再验证提现归属；不得以当前或最新尝试替代调用方观察到的目标。 */
    private LockedAttempt lockExpectedAttempt(Long withdrawalId, String transactionNo) {
        Preconditions.checkArgument(withdrawalId != null && withdrawalId > 0
                        && PaymentTransactionNumbers.isValidFormat(transactionNo),
                messages.get("system.withdrawal.transfer.target.invalid"));
        LockedAttempt attempt = lockAttempt(transactionNo);
        Preconditions.checkCondition(withdrawalId.equals(attempt.getWithdrawal().getId()),
                messages.get("system.withdrawal.state.changed"));
        return attempt;
    }

    /**
     * 锁定一条已有支付交易后再锁所属提现，返回同一事务中的记录对。
     * <p>同步结果、Provider 回调和管理员操作共用此顺序，避免相反锁序形成死锁环。</p>
     */
    private LockedAttempt lockAttempt(String transactionNo) {
        Preconditions.checkArgument(PaymentTransactionNumbers.isValidFormat(transactionNo),
                messages.get("system.withdrawal.transfer.result.invalid"));
        PaymentTransactionBo transaction = paymentTransactions
                .getByTransactionNo(transactionNo, true);
        WithdrawalBo withdrawal = transaction == null
                || transaction.getType() != PaymentTransactionType.WITHDRAWAL
                ? null
                : withdrawalDao.selectByIdForUpdate(transaction.getRefId());
        Preconditions.checkCondition(withdrawal != null,
                messages.get("system.withdrawal.notFound"));
        Preconditions.checkCondition(transaction.getOperation()
                        == PaymentOperation.TRANSFER
                        && withdrawal.getId().equals(transaction.getRefId()),
                messages.get("system.withdrawal.transfer.result.invalid"));
        return new LockedAttempt(withdrawal, transaction);
    }

    private String requireTransactionNo(AttemptHandle handle) {
        Preconditions.checkArgument(handle != null
                        && PaymentTransactionNumbers.isValidFormat(
                        handle.getTransactionNo()),
                messages.get("system.withdrawal.transfer.result.invalid"));
        return handle.getTransactionNo();
    }

    private void requireLatestAttemptPermitsCreation(WithdrawalBo withdrawal) {
        PaymentTransactionBo latest = paymentTransactions.getLatestTransfer(
                withdrawal.getId(), false);
        boolean valid = withdrawal.getStatus() == WithdrawalStatus.APPROVED
                ? latest == null
                : latest != null
                && latest.getStatus() == PaymentTransactionStatus.FAILED;
        Preconditions.checkCondition(valid,
                messages.get("system.withdrawal.state.changed"));
    }

    private PaymentTransactionBo buildTransaction(
            WithdrawalBo withdrawal,
            PaymentChannelBo channel,
            String providerBankCode) {
        String transactionNo = PaymentTransactionNumbers.generate();
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setRefId(withdrawal.getId());
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo(transactionNo);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(withdrawal.getNetAmount());
        transaction.setInitiatedAt(
                clock.instant().truncatedTo(ChronoUnit.SECONDS));
        transaction.setCallbackUrl(callbackUrls.create(
                PaymentOperation.TRANSFER, transactionNo).toString());
        transaction.setPaymentChannelId(channel.getId());
        transaction.setChannelTitle(channel.getTitle());
        transaction.setProvider(channel.getProvider());
        transaction.setProviderChannelCode(channel.getProviderChannelCode());
        transaction.setAppId(channel.getAppId());
        transaction.setProviderBankCode(providerBankCode);
        transaction.setMchId(channel.getMchId());
        transaction.setEndpoint(channel.getTransferEndpoint());
        transaction.setSecret(channel.getTransferSecret());
        return transaction;
    }

    private TransferInitiationRequest requireInvocationRequest(
            WithdrawalBo withdrawal,
            PaymentTransactionBo transaction) {
        String collectionSecret = null;
        // Suppay 同步代付响应使用当前代收密钥验签，这是执行快照之外的既定协议例外；请求和回调仍用代付密钥。
        if (transaction.getProvider() == PaymentProvider.SUPPAY) {
            PaymentChannelBo channel = paymentChannels.getById(
                    transaction.getPaymentChannelId());
            Preconditions.checkCondition(channel != null
                            && channel.getProvider() == PaymentProvider.SUPPAY,
                    messages.get(
                            "system.withdrawal.transfer.channel.unavailable"));
            collectionSecret = channel.getCollectionSecret();
        }
        try {
            return new TransferInitiationRequest(
                    new TransferChannelConfig(
                            transaction.getMchId(),
                            transaction.getAppId(),
                            transaction.getProviderChannelCode(),
                            URI.create(transaction.getEndpoint()),
                            transaction.getSecret(),
                            collectionSecret),
                    transaction.getTransactionNo(),
                    transaction.getAmount(),
                    transaction.getInitiatedAt(),
                    URI.create(transaction.getCallbackUrl()),
                    "Withdrawal " + transaction.getTransactionNo(),
                    new TransferRecipient(
                            transaction.getProviderBankCode(),
                            withdrawal.getAccountHolder(),
                            withdrawal.getAccountNumber()));
        } catch (RuntimeException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.withdrawal.transfer.result.invalid"),
                    exception);
        }
    }

    /** 已选定代付尝试的最小身份句柄，不携带可被替换的当前尝试推断。 */
    @Value
    @AllArgsConstructor(access = AccessLevel.PACKAGE)
    public static class AttemptHandle {
        /** 已创建或已确认可重试的代付尝试交易号。 */
        String transactionNo;
    }

    /** 为一次 Provider 外呼准备的目标 Provider 与代付请求。 */
    @Value
    @AllArgsConstructor(access = AccessLevel.PACKAGE)
    public static class PreparedTransfer {
        /** 执行该请求的 Provider。 */
        PaymentProvider provider;
        /** 由本次尝试事实与收款资料构造的代付请求。 */
        TransferInitiationRequest request;
    }

    /** 同一事务中已锁定的代付交易及所属提现记录。 */
    @Value
    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    private static class LockedAttempt {
        /** 该代付尝试所属的提现记录。 */
        WithdrawalBo withdrawal;
        /** 按确切交易号锁定的代付支付交易。 */
        PaymentTransactionBo transaction;
    }
}
