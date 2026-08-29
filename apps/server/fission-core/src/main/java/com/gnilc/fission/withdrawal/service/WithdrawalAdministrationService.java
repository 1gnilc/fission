package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.DecimalRules;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.WithdrawalTransferStateRules;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalRecipientChangeLogBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferInitiationDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRecipientDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalTerminationDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferAttemptVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferChannelOptionVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class WithdrawalAdministrationService {
    private static final Set<WithdrawalStatus> PENDING_WORK_STATUSES = Set.of(
            WithdrawalStatus.PENDING,
            WithdrawalStatus.APPROVED,
            WithdrawalStatus.TRANSFER_INITIATING,
            WithdrawalStatus.TRANSFERRING,
            WithdrawalStatus.TRANSFER_RETRY_PENDING);

    private final WithdrawalDao withdrawalDao;
    private final WithdrawalRecordService withdrawalRecordService;
    private final WithdrawalReleaseService withdrawalReleaseService;
    private final WithdrawalTransferService withdrawalTransferService;
    private final WithdrawalCompletionService withdrawalCompletionService;
    private final PaymentSubTransactionApplication subTransactions;
    private final WithdrawalRecipientChangeLogService withdrawalRecipientChangeLogService;
    private final PaymentTransactionService paymentTransactionService;
    private final PaymentBankService paymentBankService;
    private final PaymentChannelService paymentChannelService;
    private final UserContextService userContextService;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public WithdrawalAdministrationService(
            WithdrawalDao withdrawalDao,
            WithdrawalRecordService withdrawalRecordService,
            WithdrawalReleaseService withdrawalReleaseService,
            WithdrawalTransferService withdrawalTransferService,
            WithdrawalCompletionService withdrawalCompletionService,
            PaymentSubTransactionApplication subTransactions,
            WithdrawalRecipientChangeLogService withdrawalRecipientChangeLogService,
            PaymentTransactionService paymentTransactionService,
            PaymentBankService paymentBankService,
            PaymentChannelService paymentChannelService,
            UserContextService userContextService,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.withdrawalDao = withdrawalDao;
        this.withdrawalRecordService = withdrawalRecordService;
        this.withdrawalReleaseService = withdrawalReleaseService;
        this.withdrawalTransferService = withdrawalTransferService;
        this.withdrawalCompletionService = withdrawalCompletionService;
        this.subTransactions = subTransactions;
        this.withdrawalRecipientChangeLogService = withdrawalRecipientChangeLogService;
        this.paymentTransactionService = paymentTransactionService;
        this.paymentBankService = paymentBankService;
        this.paymentChannelService = paymentChannelService;
        this.userContextService = userContextService;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    public PageResult<AdminWithdrawalVo> getPage(AdminWithdrawalPageDto dto) {
        validateQuery(dto);
        IPage<?> requested = dto.getPage();
        IPage<AdminWithdrawalVo> page = withdrawalDao.selectAdminPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto);
        enrich(page.getRecords());
        return PageResult.of(page);
    }

    public WithdrawalPendingCountVo getPendingCount() {
        WithdrawalPendingCountVo result = new WithdrawalPendingCountVo();
        result.setCount(withdrawalRecordService.countByStatuses(
                PENDING_WORK_STATUSES));
        return result;
    }

    public AdminWithdrawalDetailVo getDetail(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        AdminWithdrawalDetailVo result = withdrawalDao.selectAdminDetail(id);
        Preconditions.checkCondition(result != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        List<PaymentTransactionBo> attempts =
                paymentTransactionService.getTransferHistory(id);
        enrichOne(result, attempts);
        result.setTransferAttempts(attempts.stream()
                .map(this::toAttemptVo)
                .toList());
        return result;
    }

    public List<TransferChannelOptionVo> getTransferChannels(Long id) {
        WithdrawalBo withdrawal = requireExisting(id);
        Preconditions.checkCondition(withdrawal.getStatus() == WithdrawalStatus.APPROVED
                        || withdrawal.getStatus()
                        == WithdrawalStatus.TRANSFER_RETRY_PENDING,
                i18nMessageService.get("system.withdrawal.state.changed"));
        Preconditions.checkCondition(paymentTransactionService.getActiveTransfer(
                        id, false) == null,
                i18nMessageService.get("system.withdrawal.transfer.attempt.inconsistent"));
        PaymentBankRouting routing = paymentBankService.requireRouting(
                withdrawal.getPaymentBankId());
        return paymentChannelService.listEnabled().stream()
                .filter(channel -> routing.supports(channel.getProvider()))
                .sorted((left, right) -> {
                    int priority = right.getPriority().compareTo(
                            left.getPriority());
                    return priority != 0
                            ? priority : left.getId().compareTo(right.getId());
                })
                .map(this::toChannelOption)
                .toList();
    }

    @Transactional
    public void approve(Long id) {
        requireStatus(id, WithdrawalStatus.PENDING);
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        id,
                        WithdrawalStatus.PENDING,
                        WithdrawalStatus.APPROVED,
                        clock.instant(),
                        null,
                        null) == 1,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void reject(Long id, WithdrawalRejectionDto dto) {
        String reason = validateRequired(dto == null ? null : dto.getReason(),
                i18nMessageService.get("system.withdrawal.rejection.reason.invalid"));
        WithdrawalBo withdrawal = requireRejectable(id);
        withdrawalReleaseService.release(withdrawal);
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        id,
                        withdrawal.getStatus(),
                        WithdrawalStatus.REJECTED,
                        clock.instant(),
                        null,
                        reason) == 1,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    public TransferInitiationVo initiateTransfer(
            Long id, TransferInitiationDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.transfer.channel.unavailable"));
        return withdrawalTransferService.initiate(
                id, dto.getPaymentChannelId());
    }

    public TransferInitiationVo retryTransfer(Long id) {
        return withdrawalTransferService.retry(id);
    }

    public void confirmTransferAcknowledged(
            Long id, TransferReconciliationDto dto) {
        withdrawalCompletionService.confirmAcknowledged(
                id, userContextService.getUserId(), reconciliationReason(dto));
    }

    public void confirmTransferSucceeded(
            Long id, TransferReconciliationDto dto) {
        applyAdminTransfer(
                id, dto, PaymentSubTransactionOutcome.SUCCEEDED);
    }

    public void confirmTransferFailed(
            Long id, TransferReconciliationDto dto) {
        applyAdminTransfer(
                id, dto, PaymentSubTransactionOutcome.FAILED);
    }

    private void applyAdminTransfer(
            Long withdrawalId,
            TransferReconciliationDto dto,
            PaymentSubTransactionOutcome outcome) {
        String reason = reconciliationReason(dto);
        PaymentTransactionBo transaction = paymentTransactionService
                .getActiveTransfer(withdrawalId, false);
        Preconditions.checkCondition(transaction != null,
                i18nMessageService.get("system.withdrawal.transfer.attempt.inconsistent"));
        PaymentSubTransactionResult result = subTransactions.apply(
                new VerifiedPaymentSubTransaction(
                PaymentOperation.TRANSFER,
                transaction.getTransactionNo(),
                null,
                outcome,
                transaction.getProviderTransactionNo(),
                null,
                transaction.getAmount(),
                PaymentCompletionSource.ADMIN,
                userContextService.getUserId(),
                reason));
        Preconditions.checkCondition(
                result.getStatus() == PaymentSubTransactionStatus.APPLIED,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void terminateTransfer(Long id, WithdrawalTerminationDto dto) {
        String reason = validateRequired(dto == null ? null : dto.getReason(),
                i18nMessageService.get("system.withdrawal.termination.reason.invalid"));
        WithdrawalBo withdrawal = requireStatus(
                id, WithdrawalStatus.TRANSFER_RETRY_PENDING);
        Preconditions.checkCondition(paymentTransactionService.getActiveTransfer(
                        id, true) == null,
                i18nMessageService.get("system.withdrawal.transfer.attempt.inconsistent"));
        PaymentTransactionBo latest =
                paymentTransactionService.getLatestTransfer(id, true);
        Preconditions.checkCondition(latest != null
                        && latest.getStatus() == PaymentTransactionStatus.FAILED,
                i18nMessageService.get("system.withdrawal.transfer.attempt.inconsistent"));
        withdrawalReleaseService.release(withdrawal);
        Preconditions.checkCondition(withdrawalDao.terminate(id, reason) == 1,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void updateRecipient(Long id, WithdrawalRecipientDto dto) {
        validateRecipient(dto);
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(id);
        Preconditions.checkCondition(withdrawal != null
                        && canEditRecipient(withdrawal.getStatus()),
                i18nMessageService.get("system.withdrawal.state.changed"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        Preconditions.checkCondition(paymentTransactionService.getActiveTransfer(
                        id, true) == null,
                i18nMessageService.get("system.withdrawal.state.changed"));
        Long adminId = userContextService.getUserId();
        Preconditions.checkCondition(adminId != null && adminId > 0,
                i18nMessageService.get("system.withdrawal.state.changed"));
        PaymentBankBo bank = paymentBankService.getEnabled(dto.getPaymentBankId());
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.unavailable"));

        WithdrawalRecipientChangeLogBo change =
                new WithdrawalRecipientChangeLogBo();
        change.setCreateTime(clock.instant());
        change.setWithdrawalId(withdrawal.getId());
        change.setCustomerId(withdrawal.getCustomerId());
        change.setAdminId(adminId);
        change.setReason(dto.getReason());
        change.setBeforePaymentBankId(withdrawal.getPaymentBankId());
        change.setBeforeBankName(withdrawal.getBankName());
        change.setBeforeAccountHolder(withdrawal.getAccountHolder());
        change.setBeforeAccountNumber(withdrawal.getAccountNumber());
        change.setAfterPaymentBankId(bank.getId());
        change.setAfterBankName(bank.getName());
        change.setAfterAccountHolder(dto.getAccountHolder());
        change.setAfterAccountNumber(dto.getAccountNumber());
        Preconditions.checkError(withdrawalRecipientChangeLogService.save(change),
                i18nMessageService.get("system.withdrawal.recipient.update.failed"));
        Preconditions.checkCondition(withdrawalDao.updateRecipient(
                        id,
                        bank.getId(),
                        bank.getName(),
                        dto.getAccountHolder(),
                        dto.getAccountNumber()) == 1,
                i18nMessageService.get("system.withdrawal.recipient.update.failed"));
    }

    @Transactional
    public void updateRemark(Long id, WithdrawalRemarkDto dto) {
        String remark = dto == null ? null : dto.getRemark();
        Preconditions.checkArgument(remark == null
                        || !remark.isEmpty()
                        && remark.codePointCount(0, remark.length()) <= 500
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(remark),
                i18nMessageService.get("system.withdrawal.remark.invalid"));
        Preconditions.checkCondition(withdrawalDao.updateRemark(id, remark) == 1,
                i18nMessageService.get("system.withdrawal.notFound"));
    }

    private void enrich(List<AdminWithdrawalVo> withdrawals) {
        if (withdrawals.isEmpty()) {
            return;
        }
        List<Long> ids = withdrawals.stream().map(AdminWithdrawalVo::getId).toList();
        Map<Long, List<PaymentTransactionBo>> byWithdrawal = new HashMap<>();
        for (PaymentTransactionBo attempt
                : paymentTransactionService.getTransfersByWithdrawalIds(ids)) {
            byWithdrawal.computeIfAbsent(attempt.getRefId(), ignored ->
                    new ArrayList<>()).add(attempt);
        }
        withdrawals.forEach(withdrawal -> enrichOne(
                withdrawal,
                byWithdrawal.getOrDefault(withdrawal.getId(), List.of())));
    }

    private void enrichOne(
            AdminWithdrawalVo withdrawal,
            List<PaymentTransactionBo> attempts) {
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                attempts);
        PaymentTransactionBo active = null;
        for (PaymentTransactionBo attempt : attempts) {
            if (attempt.getStatus() == PaymentTransactionStatus.IN_PROGRESS) {
                Preconditions.checkCondition(active == null,
                        i18nMessageService.get("system.withdrawal.transfer.attempt.inconsistent"));
                active = attempt;
            }
        }
        PaymentTransactionBo current = active != null
                ? active : attempts.stream().findFirst().orElse(null);
        if (current == null) {
            return;
        }
        withdrawal.setPaymentChannelId(current.getPaymentChannelId());
        withdrawal.setChannelTitle(current.getChannelTitle());
        withdrawal.setProvider(current.getProvider());
        withdrawal.setProviderChannelCode(current.getProviderChannelCode());
        withdrawal.setTransactionNo(current.getTransactionNo());
        withdrawal.setErrorMsg(current.getErrorMsg());
    }

    private TransferAttemptVo toAttemptVo(PaymentTransactionBo attempt) {
        TransferAttemptVo result = new TransferAttemptVo();
        result.setId(attempt.getId());
        result.setTransactionNo(attempt.getTransactionNo());
        result.setStatus(attempt.getStatus());
        result.setPaymentChannelId(attempt.getPaymentChannelId());
        result.setChannelTitle(attempt.getChannelTitle());
        result.setProvider(attempt.getProvider());
        result.setProviderChannelCode(attempt.getProviderChannelCode());
        result.setAppId(attempt.getAppId());
        result.setProviderTransactionNo(attempt.getProviderTransactionNo());
        result.setAmount(attempt.getAmount());
        result.setInitiatedAt(attempt.getInitiatedAt());
        result.setCallbackUrl(attempt.getCallbackUrl());
        result.setErrorMsg(attempt.getErrorMsg());
        result.setCompletionSource(attempt.getCompletionSource());
        result.setCompletionAdminId(attempt.getCompletionAdminId());
        result.setCompletionTime(attempt.getCompletionTime());
        result.setCompletionReason(attempt.getCompletionReason());
        result.setCreateTime(attempt.getCreateTime());
        result.setUpdateTime(attempt.getUpdateTime());
        return result;
    }

    private TransferChannelOptionVo toChannelOption(PaymentChannelBo channel) {
        TransferChannelOptionVo result = new TransferChannelOptionVo();
        result.setId(channel.getId());
        result.setTitle(channel.getTitle());
        result.setProvider(channel.getProvider());
        result.setProviderChannelCode(channel.getProviderChannelCode());
        return result;
    }

    private WithdrawalBo requireExisting(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectById(id);
        Preconditions.checkCondition(withdrawal != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        return withdrawal;
    }

    private WithdrawalBo requireStatus(Long id, WithdrawalStatus expected) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(id);
        Preconditions.checkCondition(withdrawal != null
                        && withdrawal.getStatus() == expected,
                i18nMessageService.get("system.withdrawal.state.changed"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        return withdrawal;
    }

    private WithdrawalBo requireRejectable(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(id);
        Preconditions.checkCondition(withdrawal != null
                        && (withdrawal.getStatus() == WithdrawalStatus.PENDING
                        || withdrawal.getStatus() == WithdrawalStatus.APPROVED),
                i18nMessageService.get("system.withdrawal.state.changed"));
        WithdrawalTransferStateRules.requireValid(
                withdrawal.getId(),
                withdrawal.getStatus(),
                withdrawal.getTerminationReason(),
                paymentTransactionService.getTransferHistory(withdrawal.getId()));
        return withdrawal;
    }

    private boolean canEditRecipient(WithdrawalStatus status) {
        return status == WithdrawalStatus.PENDING
                || status == WithdrawalStatus.APPROVED
                || status == WithdrawalStatus.TRANSFER_RETRY_PENDING;
    }

    private void validateRecipient(WithdrawalRecipientDto dto) {
        Preconditions.checkArgument(dto != null
                        && dto.getPaymentBankId() != null
                        && dto.getPaymentBankId() > 0
                        && ClientBusinessStringRules.isCanonicalDisplayName(
                        dto.getAccountHolder(), 100)
                        && validProtocolValue(dto.getAccountNumber(), 191),
                i18nMessageService.get("system.withdrawal.recipient.invalid"));
        validateRequired(dto.getReason(),
                i18nMessageService.get(
                        "system.withdrawal.recipient.reason.invalid"));
    }

    private boolean validProtocolValue(String value, int maximum) {
        return StringUtils.isNotEmpty(value)
                && value.codePointCount(0, value.length()) <= maximum
                && !ClientBusinessStringRules.hasBoundaryWhitespace(value);
    }

    private void validateQuery(AdminWithdrawalPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null)
                        == (dto.getPhone() == null),
                i18nMessageService.get(
                        "system.customer.phone.complete.required"));
        validateAmount(dto.getAmountMin());
        validateAmount(dto.getAmountMax());
        Preconditions.checkArgument(dto.getAmountMin() == null
                        || dto.getAmountMax() == null
                        || dto.getAmountMax().compareTo(dto.getAmountMin()) >= 0,
                i18nMessageService.get("system.withdrawal.amount.range.invalid"));
        validateRange(dto.getAppliedFrom(), dto.getAppliedTo());
        validateRange(dto.getReviewedFrom(), dto.getReviewedTo());
        validateRange(dto.getPaidFrom(), dto.getPaidTo());
    }

    private void validateAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount == null
                        || amount.signum() == 0
                        || DecimalRules.isPositiveInteger(amount),
                i18nMessageService.get("system.withdrawal.amount.range.invalid"));
    }

    private void validateRange(Instant from, Instant to) {
        Preconditions.checkArgument(from == null || to == null || !from.isAfter(to),
                i18nMessageService.get("system.withdrawal.time.range.invalid"));
    }

    private String reconciliationReason(TransferReconciliationDto dto) {
        return dto == null ? null : dto.getReason();
    }

    private String validateRequired(String value, String errorMessage) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(value)
                        && value.codePointCount(0, value.length()) <= 500
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value),
                errorMessage);
        return value;
    }

}
