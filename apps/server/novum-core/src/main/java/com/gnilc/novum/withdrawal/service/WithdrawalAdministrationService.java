package com.gnilc.novum.withdrawal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.context.UserContextService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.utils.DecimalRules;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.novum.withdrawal.entity.vo.TransferInitiationVo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class WithdrawalAdministrationService {
    private final WithdrawalDao withdrawalDao;
    private final WithdrawalReleaseService release;
    private final WithdrawalTransferService transfers;
    private final WithdrawalCompletionService completion;
    private final UserContextService userContext;
    private final Clock clock;
    private final I18nMessageService messages;

    public WithdrawalAdministrationService(
            WithdrawalDao withdrawalDao,
            WithdrawalReleaseService release,
            WithdrawalTransferService transfers,
            WithdrawalCompletionService completion,
            UserContextService userContext,
            Clock clock,
            I18nMessageService messages) {
        this.withdrawalDao = withdrawalDao;
        this.release = release;
        this.transfers = transfers;
        this.completion = completion;
        this.userContext = userContext;
        this.clock = clock;
        this.messages = messages;
    }

    public PageResult<AdminWithdrawalVo> getPage(AdminWithdrawalPageDto dto) {
        validateQuery(dto);
        IPage<?> requested = dto.getPage();
        IPage<AdminWithdrawalVo> page = withdrawalDao.selectAdminPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto);
        return PageResult.of(page);
    }

    public AdminWithdrawalDetailVo getDetail(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                messages.get("system.withdrawal.notFound"));
        AdminWithdrawalDetailVo result = withdrawalDao.selectAdminDetail(id);
        Preconditions.checkCondition(result != null,
                messages.get("system.withdrawal.notFound"));
        return result;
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
                messages.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void reject(Long id, WithdrawalRejectionDto dto) {
        String reason = validateRequired(dto == null ? null : dto.getReason(),
                messages.get("system.withdrawal.rejection.reason.invalid"));
        WithdrawalBo withdrawal = requireRejectable(id);
        release.release(withdrawal);
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        id,
                        withdrawal.getStatus(),
                        WithdrawalStatus.REJECTED,
                        clock.instant(),
                        null,
                        reason) == 1,
                messages.get("system.withdrawal.state.changed"));
    }

    public TransferInitiationVo initiateTransfer(Long id) {
        return transfers.initiate(id);
    }

    public void confirmTransferSucceeded(
            Long id,
            TransferReconciliationDto dto) {
        completion.confirmSucceeded(
                id,
                userContext.getUserId(),
                dto == null ? null : dto.getReason());
    }

    public void confirmTransferFailed(
            Long id,
            TransferReconciliationDto dto) {
        completion.confirmFailed(
                id,
                userContext.getUserId(),
                dto == null ? null : dto.getReason());
    }

    @Transactional
    public void updateRemark(Long id, WithdrawalRemarkDto dto) {
        String remark = dto == null ? null : dto.getRemark();
        Preconditions.checkArgument(remark == null
                        || !remark.isEmpty()
                        && remark.codePointCount(0, remark.length()) <= 500
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(remark),
                messages.get("system.withdrawal.remark.invalid"));
        Preconditions.checkCondition(withdrawalDao.updateRemark(id, remark) == 1,
                messages.get("system.withdrawal.notFound"));
    }

    private WithdrawalBo requireStatus(Long id, WithdrawalStatus expected) {
        Preconditions.checkArgument(id != null && id > 0,
                messages.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(id);
        Preconditions.checkCondition(withdrawal != null
                        && withdrawal.getStatus() == expected,
                messages.get("system.withdrawal.state.changed"));
        return withdrawal;
    }

    private WithdrawalBo requireRejectable(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                messages.get("system.withdrawal.notFound"));
        WithdrawalBo withdrawal = withdrawalDao.selectByIdForUpdate(id);
        Preconditions.checkCondition(withdrawal != null
                        && (withdrawal.getStatus() == WithdrawalStatus.PENDING
                        || withdrawal.getStatus() == WithdrawalStatus.APPROVED),
                messages.get("system.withdrawal.state.changed"));
        return withdrawal;
    }

    private void validateQuery(AdminWithdrawalPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.withdrawal.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                messages.get("system.customer.phone.complete.required"));
        validateAmount(dto.getAmountMin());
        validateAmount(dto.getAmountMax());
        Preconditions.checkArgument(dto.getAmountMin() == null
                        || dto.getAmountMax() == null
                        || dto.getAmountMax().compareTo(dto.getAmountMin()) >= 0,
                messages.get("system.withdrawal.amount.range.invalid"));
        validateRange(dto.getAppliedFrom(), dto.getAppliedTo());
        validateRange(dto.getReviewedFrom(), dto.getReviewedTo());
        validateRange(dto.getPaidFrom(), dto.getPaidTo());
    }

    private void validateAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount == null
                        || amount.signum() >= 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(amount),
                messages.get("system.withdrawal.amount.range.invalid"));
    }

    private void validateRange(Instant from, Instant to) {
        Preconditions.checkArgument(from == null || to == null || from.isBefore(to),
                messages.get("system.withdrawal.time.range.invalid"));
    }

    private String validateRequired(String value, String message) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(value)
                        && value.codePointCount(0, value.length()) <= 500
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value),
                message);
        return value;
    }
}
