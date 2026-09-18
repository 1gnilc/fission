package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.StringRules;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.setting.service.WithdrawalSubmissionWindow;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.dto.TransferAcknowledgementDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferInitiationDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferRetryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalQueryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRecipientDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSummaryQueryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalTerminationDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.TransferAttemptVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferChannelOptionVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalSummaryVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 编排客户提现提交和管理员意图；资金占用、审核与代付尝试保持各自明确的状态责任。 */
@Service
public class WithdrawalService {
    private static final Set<WithdrawalStatus> PENDING_WORK_STATUSES = Set.of(
            WithdrawalStatus.PENDING,
            WithdrawalStatus.APPROVED,
            WithdrawalStatus.TRANSFER_INITIATING,
            WithdrawalStatus.TRANSFERRING,
            WithdrawalStatus.TRANSFER_RETRY_PENDING);
    private final CustomerContextService customerContextService;
    private final CustomerService customerService;
    private final CustomerPaymentPasswordService paymentPasswordService;
    private final WithdrawalAccountService withdrawalAccountService;
    private final PaymentBankService paymentBankService;
    private final WithdrawalAmountOptionService withdrawalAmountOptionService;
    private final SettingService settingService;
    private final WithdrawalRecordService withdrawalRecordService;
    private final CustomerBalanceMovementService balanceMovements;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;
    private final WithdrawalDao withdrawalDao;
    private final WithdrawalReleaseService withdrawalReleaseService;
    private final WithdrawalTransferInitiationExecutor transferInitiationExecutor;
    private final WithdrawalTransferService withdrawalTransfers;
    private final PaymentTransactionService paymentTransactionService;
    private final PaymentChannelService paymentChannelService;
    private final UserContextService userContextService;

    public WithdrawalService(
            CustomerContextService customerContextService,
            CustomerService customerService,
            CustomerPaymentPasswordService paymentPasswordService,
            WithdrawalAccountService withdrawalAccountService,
            PaymentBankService paymentBankService,
            WithdrawalAmountOptionService withdrawalAmountOptionService,
            SettingService settingService,
            WithdrawalRecordService withdrawalRecordService,
            CustomerBalanceMovementService balanceMovements,
            Clock clock,
            I18nMessageService i18nMessageService,
            WithdrawalDao withdrawalDao,
            WithdrawalReleaseService withdrawalReleaseService,
            WithdrawalTransferInitiationExecutor transferInitiationExecutor,
            WithdrawalTransferService withdrawalTransfers,
            PaymentTransactionService paymentTransactionService,
            PaymentChannelService paymentChannelService,
            UserContextService userContextService) {
        this.customerContextService = customerContextService;
        this.customerService = customerService;
        this.paymentPasswordService = paymentPasswordService;
        this.withdrawalAccountService = withdrawalAccountService;
        this.paymentBankService = paymentBankService;
        this.withdrawalAmountOptionService = withdrawalAmountOptionService;
        this.settingService = settingService;
        this.withdrawalRecordService = withdrawalRecordService;
        this.balanceMovements = balanceMovements;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
        this.withdrawalDao = withdrawalDao;
        this.withdrawalReleaseService = withdrawalReleaseService;
        this.transferInitiationExecutor = transferInitiationExecutor;
        this.withdrawalTransfers = withdrawalTransfers;
        this.paymentTransactionService = paymentTransactionService;
        this.paymentChannelService = paymentChannelService;
        this.userContextService = userContextService;
    }

    /**
     * 在同一事务中校验客户提现资格、账户、支付密码、金额选项与当前提交窗口，并占用申请全额。
     * <p>手续费按本次申请冻结为整数 NGN，净额用于代付；任何后续持久化失败都会回滚本次资金占用。</p>
     */
    @Transactional
    public WithdrawalSummaryVo submit(WithdrawalSubmitDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.request.required"));
        CustomerBo sessionCustomer = customerContextService.requireCurrentCustomer();
        // 提现记录尚未创建；按 ADR-0037 先锁客户并读取持久资格，不能用会话里的旧快照判断。
        CustomerBo customer = customerService.getCustomer(sessionCustomer.getId(), true);
        Preconditions.checkCondition(customer != null,
                i18nMessageService.get("system.customer.notFound"));
        Preconditions.checkCondition(Boolean.TRUE.equals(customer.getEverPurchasedProduct()),
                i18nMessageService.get("system.withdrawal.eligibility.required"));
        WithdrawalAccountBo account = withdrawalAccountService.getByCustomerId(customer.getId());
        Preconditions.checkCondition(account != null,
                i18nMessageService.get("system.withdrawal.account.unavailable"));
        verifyPaymentPassword(customer, dto.getPaymentPassword());
        PaymentBankBo bank = paymentBankService.getEnabled(account.getPaymentBankId());
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.unavailable"));
        BigDecimal amount;
        try {
            String value = dto.getAmount();
            if (value == null || !value.matches("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?")) {
                throw new IllegalArgumentException("Invalid Withdrawal amount");
            }
            amount = new BigDecimal(value);
            if (amount.signum() <= 0 || !DecimalUtils.hasAtMostDecimalPlaces(amount, 0)) {
                throw new IllegalArgumentException("Invalid Withdrawal amount");
            }
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.withdrawal.amount.invalid"), exception);
        }
        WithdrawalAmountOptionBo option = withdrawalAmountOptionService.getByAmount(amount);
        Preconditions.checkArgument(option != null,
                i18nMessageService.get("system.withdrawal.amount.unavailable"));
        WithdrawalSettings configuration = settingService.getWithdrawalSettings();
        Preconditions.checkCondition(configuration.getSubmissionWindow()
                        .isSubmissionAllowed(clock.instant()),
                i18nMessageService.get("system.withdrawal.submissionWindow.closed"));
        Preconditions.checkArgument(amount.compareTo(configuration.getMinAmount()) >= 0
                        && amount.compareTo(configuration.getMaxAmount()) <= 0,
                i18nMessageService.get("system.withdrawal.amount.range.invalid"));
        BigDecimal feeRate = configuration.getFeeRate();
        Preconditions.checkArgument(feeRate != null && feeRate.signum() >= 0,
                i18nMessageService.get("system.withdrawal.amount.invalid"));
        BigDecimal fee = amount.multiply(feeRate)
                .divide(new BigDecimal("100"), 0, java.math.RoundingMode.HALF_UP);
        BigDecimal netAmount = amount.subtract(fee);
        Preconditions.checkArgument(netAmount.signum() > 0,
                i18nMessageService.get("system.withdrawal.netAmount.invalid"));
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setCreateTime(clock.instant());
        withdrawal.setCustomerId(customer.getId());
        withdrawal.setPaymentBankId(bank.getId());
        withdrawal.setAccountHolder(account.getAccountHolder());
        withdrawal.setAccountNumber(account.getAccountNumber());
        withdrawal.setBankName(bank.getName());
        withdrawal.setAmount(amount);
        withdrawal.setFee(fee);
        withdrawal.setNetAmount(netAmount);
        withdrawal.setStatus(WithdrawalStatus.PENDING);
        Preconditions.checkError(withdrawalRecordService.save(withdrawal),
                i18nMessageService.get("system.withdrawal.create.failed"));
        balanceMovements.apply(
                customer.getId(),
                LedgerType.WITHDRAWAL_HOLD,
                amount,
                withdrawal.getId().toString());
        return toSummaryVo(withdrawal);
    }

    /** 按当前配置返回手续费、时间窗口及范围内金额选项；这是展示结果，提交时仍由业务入口重新校验资格和配置。 */
    public WithdrawalConfigVo getConfig() {
        WithdrawalSettings configuration = settingService.getWithdrawalSettings();
        WithdrawalConfigVo result = new WithdrawalConfigVo();
        result.setFeeRate(configuration.getFeeRate());
        result.setMinAmount(configuration.getMinAmount());
        result.setMaxAmount(configuration.getMaxAmount());
        WithdrawalSubmissionWindow window = configuration.getSubmissionWindow();
        result.setSubmissionWindowEnabled(window.isEnabled());
        result.setSubmissionWeekdays(window.getAllowedWeekdays());
        result.setSubmissionStart(window.getStartTime().toString());
        result.setSubmissionEnd(window.getEndTime().toString());
        result.setSubmissionAllowed(window.isSubmissionAllowed(clock.instant()));
        result.setAmounts(withdrawalAmountOptionService.getList().stream()
                .map(option -> option.getAmount())
                .filter(amount -> isWithinRange(amount, configuration))
                .toList());
        return result;
    }

    private boolean isWithinRange(
            BigDecimal amount,
            WithdrawalSettings configuration) {
        return amount.compareTo(configuration.getMinAmount()) >= 0
                && amount.compareTo(configuration.getMaxAmount()) <= 0;
    }

    /** 查询当前 Customer 的 Withdrawal 摘要。 */
    public PageResult<WithdrawalSummaryVo> getSummaryPage(WithdrawalSummaryQueryDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.query.required"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<WithdrawalBo> page = withdrawalRecordService.lambdaQuery()
                .eq(WithdrawalBo::getCustomerId, customer.getId())
                .in(dto.getStatuses() != null && !dto.getStatuses().isEmpty(),
                        WithdrawalBo::getStatus,
                        dto.getStatuses())
                .orderByDesc(WithdrawalBo::getCreateTime)
                .orderByDesc(WithdrawalBo::getId)
                .page(dto.getPage());
        return PageResult.of(page, page.getRecords().stream().map(this::toSummaryVo).toList());
    }

    /** 查询属于当前 Customer 的 Withdrawal 摘要。 */
    public WithdrawalSummaryVo getSummary(Long id) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        WithdrawalBo withdrawal = withdrawalRecordService.lambdaQuery()
                .eq(WithdrawalBo::getId, id)
                .eq(WithdrawalBo::getCustomerId, customer.getId())
                .one();
        Preconditions.checkCondition(withdrawal != null,
                i18nMessageService.get("system.withdrawal.notFound"));
        return toSummaryVo(withdrawal);
    }

    private void verifyPaymentPassword(CustomerBo customer, String paymentPassword) {
        Preconditions.checkCondition(StringUtils.isNotBlank(customer.getPaymentPassword()),
                i18nMessageService.get("system.customer.paymentPassword.unset"));
        PasswordVerifyResult result = paymentPasswordService.verifyPaymentPassword(
                customer.getId(), paymentPassword);
        Preconditions.checkCondition(result != PasswordVerifyResult.LOCKED,
                i18nMessageService.get("system.customer.paymentPassword.locked"));
        Preconditions.checkArgument(result == PasswordVerifyResult.CORRECT,
                i18nMessageService.get("system.customer.paymentPassword.current.incorrect"));
    }

    private WithdrawalSummaryVo toSummaryVo(WithdrawalBo withdrawal) {
        WithdrawalSummaryVo result = new WithdrawalSummaryVo();
        result.setId(withdrawal.getId());
        result.setPaymentBankId(withdrawal.getPaymentBankId());
        result.setAccountHolder(withdrawal.getAccountHolder());
        result.setAccountNumber(withdrawal.getAccountNumber());
        result.setBankName(withdrawal.getBankName());
        result.setAmount(withdrawal.getAmount());
        result.setFee(withdrawal.getFee());
        result.setNetAmount(withdrawal.getNetAmount());
        result.setStatus(withdrawal.getStatus());
        result.setCreateTime(withdrawal.getCreateTime());
        result.setReviewTime(withdrawal.getReviewTime());
        result.setPaidTime(withdrawal.getPaidTime());
        result.setRejectionReason(withdrawal.getRejectionReason());
        return result;
    }

    public PageResult<WithdrawalVo> getPage(WithdrawalQueryDto dto) {
        validateQuery(dto);
        IPage<WithdrawalVo> page = withdrawalDao.selectWithdrawalPage(
                dto.getPage(), dto);
        enrich(page.getRecords());
        return PageResult.of(page);
    }

    public WithdrawalPendingCountVo getPendingCount() {
        WithdrawalPendingCountVo result = new WithdrawalPendingCountVo();
        result.setCount(withdrawalRecordService.countByStatuses(
                PENDING_WORK_STATUSES));
        return result;
    }

    public WithdrawalDetailVo getDetail(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalDetailVo result = withdrawalDao.selectWithdrawalDetail(id);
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

    /** 仅拒绝仍处于 PENDING 或 APPROVED 的提现，在同一事务中释放申请全额并写入拒绝终态。 */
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

    @Transactional(propagation = Propagation.NEVER)
    public TransferInitiationVo initiateTransfer(
            Long id, TransferInitiationDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.transfer.channel.unavailable"));
        return transferInitiationExecutor.initiate(
                id, dto.getPaymentChannelId());
    }

    @Transactional(propagation = Propagation.NEVER)
    public TransferInitiationVo retryTransfer(Long id, TransferRetryDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.transfer.target.invalid"));
        return transferInitiationExecutor.retry(id, dto.getExpectedTransactionNo());
    }

    @Transactional(propagation = Propagation.NEVER)
    public void confirmTransferAcknowledged(
            Long id, TransferAcknowledgementDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.transfer.target.invalid"));
        withdrawalTransfers.acknowledge(
                id, dto.getExpectedTransactionNo());
    }

    @Transactional(propagation = Propagation.NEVER)
    public void confirmTransferSucceeded(
            Long id, TransferReconciliationDto dto) {
        applyAdminTransfer(
                id, dto, PaymentSubTransactionOutcome.SUCCEEDED);
    }

    @Transactional(propagation = Propagation.NEVER)
    public void confirmTransferFailed(
            Long id, TransferReconciliationDto dto) {
        applyAdminTransfer(
                id, dto, PaymentSubTransactionOutcome.FAILED);
    }

    private void applyAdminTransfer(
            Long withdrawalId,
            TransferReconciliationDto dto,
            PaymentSubTransactionOutcome outcome) {
        String reason = validateReconciliation(dto);
        PaymentSubTransactionResult result = withdrawalTransfers.reconcileOutcome(
                withdrawalId,
                dto.getExpectedTransactionNo(),
                outcome,
                requireCurrentAdmin(),
                reason);
        Preconditions.checkCondition(
                result.getStatus() == PaymentSubTransactionStatus.APPLIED
                        || result.getStatus()
                        == PaymentSubTransactionStatus.DUPLICATE,
                i18nMessageService.get("system.withdrawal.state.changed"));
    }

    @Transactional(propagation = Propagation.NEVER)
    public void terminateTransfer(Long id, WithdrawalTerminationDto dto) {
        String reason = validateRequired(dto == null ? null : dto.getReason(),
                i18nMessageService.get("system.withdrawal.termination.reason.invalid"));
        withdrawalTransfers.terminate(id, reason);
    }

    @Transactional(propagation = Propagation.NEVER)
    public void updateRecipient(Long id, WithdrawalRecipientDto dto) {
        validateRecipient(dto);
        String reason = validateOptionalReason(dto.getReason(),
                i18nMessageService.get("system.withdrawal.recipient.reason.invalid"));
        withdrawalTransfers.replaceRecipient(
                id,
                dto.getPaymentBankId(),
                dto.getAccountHolder(),
                dto.getAccountNumber(),
                reason,
                requireCurrentAdmin());
    }

    @Transactional
    public void updateRemark(Long id, WithdrawalRemarkDto dto) {
        String remark = dto == null ? null : dto.getRemark();
        Preconditions.checkArgument(remark == null
                        || !remark.isEmpty()
                        && remark.codePointCount(0, remark.length()) <= 500
                        && !StringRules.hasEdgeWhitespace(remark),
                i18nMessageService.get("system.withdrawal.remark.invalid"));
        Preconditions.checkCondition(withdrawalDao.updateRemark(id, remark) == 1,
                i18nMessageService.get("system.withdrawal.notFound"));
    }

    private void enrich(List<WithdrawalVo> withdrawals) {
        if (withdrawals.isEmpty()) {
            return;
        }
        List<Long> ids = withdrawals.stream().map(WithdrawalVo::getId).toList();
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

    /** 概览优先展示唯一活动尝试，否则展示最近一次；这只是读取规则，不能用于替换管理员命令的目标尝试。 */
    private void enrichOne(
            WithdrawalVo withdrawal,
            List<PaymentTransactionBo> attempts) {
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
        return withdrawal;
    }

    private WithdrawalBo requireStatus(Long id, WithdrawalStatus expected) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(id);
        Preconditions.checkCondition(withdrawal != null
                        && withdrawal.getStatus() == expected,
                i18nMessageService.get("system.withdrawal.state.changed"));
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
        return withdrawal;
    }

    private void validateRecipient(WithdrawalRecipientDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get(
                        "system.withdrawal.recipient.required"));
        Preconditions.checkArgument(dto.getPaymentBankId() != null
                        && dto.getPaymentBankId() > 0,
                i18nMessageService.get(
                        "system.withdrawal.recipient.paymentBank.required"));
        Preconditions.checkArgument(
                StringRules.isSingleSpacedText(
                        dto.getAccountHolder(), 100),
                i18nMessageService.get(
                        "system.withdrawal.recipient.accountHolder.invalid"));
        Preconditions.checkArgument(
                validProtocolValue(dto.getAccountNumber(), 191),
                i18nMessageService.get(
                        "system.withdrawal.recipient.accountNumber.invalid"));
    }

    private boolean validProtocolValue(String value, int maximum) {
        return StringUtils.isNotEmpty(value)
                && value.codePointCount(0, value.length()) <= maximum
                && !StringRules.hasEdgeWhitespace(value);
    }

    private void validateQuery(WithdrawalQueryDto dto) {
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
                        || (amount != null && amount.signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(amount, 0)),
                i18nMessageService.get("system.withdrawal.amount.range.invalid"));
    }

    private void validateRange(Instant from, Instant to) {
        Preconditions.checkArgument(from == null || to == null || !from.isAfter(to),
                i18nMessageService.get("system.withdrawal.time.range.invalid"));
    }

    private String validateReconciliation(TransferReconciliationDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.withdrawal.transfer.target.invalid"));
        return validateOptionalReason(dto.getReason(),
                i18nMessageService.get("system.withdrawal.transfer.reconciliation.invalid"));
    }

    private String validateOptionalReason(String value, String errorMessage) {
        if (value == null || value.isBlank()) return null;
        Preconditions.checkArgument(value.codePointCount(0, value.length()) <= 500
                        && !StringRules.hasEdgeWhitespace(value), errorMessage);
        return value;
    }

    private Long requireCurrentAdmin() {
        Long adminId = userContextService.getUserId();
        if (adminId == null || adminId <= 0) {
            throw new IllegalStateException("Current Admin User is missing");
        }
        return adminId;
    }

    private String validateRequired(String value, String errorMessage) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(value)
                        && value.codePointCount(0, value.length()) <= 500
                        && !StringRules.hasEdgeWhitespace(value),
                errorMessage);
        return value;
    }
}
