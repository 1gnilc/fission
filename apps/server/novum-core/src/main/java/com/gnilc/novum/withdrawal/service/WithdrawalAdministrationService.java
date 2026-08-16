package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalBatchPaidDto;
import com.gnilc.novum.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.utils.DecimalRules;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.utils.PageResult;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Admin Withdrawal 单向状态转换与内部 remark。 */
@Service
public class WithdrawalAdministrationService {
    private final WithdrawalDao withdrawalDao;
    private final CustomerService customers;
    private final CustomerLedgerService ledger;
    private final Clock clock;
    private final I18nMessageService messages;

    public WithdrawalAdministrationService(
            WithdrawalDao withdrawalDao,
            CustomerService customers,
            CustomerLedgerService ledger,
            Clock clock,
            I18nMessageService messages) {
        this.withdrawalDao = withdrawalDao;
        this.customers = customers;
        this.ledger = ledger;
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
                        id, WithdrawalStatus.PENDING, WithdrawalStatus.APPROVED,
                        clock.instant(), null, null) == 1,
                messages.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void reject(Long id, WithdrawalRejectionDto dto) {
        String reason = validateRequired(dto == null ? null : dto.getReason(),
                messages.get("system.withdrawal.rejection.reason.invalid"));
        WithdrawalBo withdrawal = requireStatus(id, WithdrawalStatus.PENDING);
        CustomerBo customer = customers.getCustomer(withdrawal.getCustomerId(), true);
        Preconditions.checkError(customer != null && customer.getBalance() != null,
                messages.get("system.customer.notFound"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkError(customers.increaseBalance(
                        customer.getId(), withdrawal.getAmount()),
                messages.get("system.withdrawal.release.failed"));
        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customer.getId());
        entry.setAmount(withdrawal.getAmount());
        entry.setDirection(LedgerDirection.INCOME);
        entry.setType(LedgerType.WITHDRAWAL_RELEASE);
        entry.setRef(withdrawal.getId().toString());
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(before.add(withdrawal.getAmount()));
        Preconditions.checkError(ledger.append(entry),
                messages.get("system.withdrawal.ledger.append.failed"));
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        id, WithdrawalStatus.PENDING, WithdrawalStatus.REJECTED,
                        clock.instant(), null, reason) == 1,
                messages.get("system.withdrawal.state.changed"));
    }

    @Transactional
    public void markPaid(Long id) {
        WithdrawalBo withdrawal = requireStatus(id, WithdrawalStatus.APPROVED);
        Instant paidAt = clock.instant();
        Preconditions.checkCondition(withdrawalDao.transitionStatus(
                        id, WithdrawalStatus.APPROVED, WithdrawalStatus.PAID,
                        null, paidAt, null) == 1,
                messages.get("system.withdrawal.state.changed"));
        Preconditions.checkError(customers.increaseWithdrawTotal(
                        withdrawal.getCustomerId(), withdrawal.getAmount()),
                messages.get("system.withdrawal.total.update.failed"));
    }

    @Transactional
    public void markBatchPaid(WithdrawalBatchPaidDto dto) {
        List<Long> ids = dto == null ? null : dto.getIds();
        Preconditions.checkArgument(ids != null && !ids.isEmpty() && ids.size() <= 500
                        && ids.stream().noneMatch(java.util.Objects::isNull)
                        && new HashSet<>(ids).size() == ids.size(),
                messages.get("system.withdrawal.batch.invalid"));
        List<Long> sortedIds = ids.stream().sorted().toList();
        List<WithdrawalBo> withdrawals = withdrawalDao.selectByIdsForUpdate(sortedIds);
        Preconditions.checkCondition(withdrawals.size() == sortedIds.size()
                        && withdrawals.stream().allMatch(
                        value -> value.getStatus() == WithdrawalStatus.APPROVED),
                messages.get("system.withdrawal.state.changed"));
        Instant paidAt = clock.instant();
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (WithdrawalBo withdrawal : withdrawals) {
            Preconditions.checkCondition(withdrawalDao.transitionStatus(
                            withdrawal.getId(), WithdrawalStatus.APPROVED,
                            WithdrawalStatus.PAID, null, paidAt, null) == 1,
                    messages.get("system.withdrawal.state.changed"));
            totals.merge(withdrawal.getCustomerId(), withdrawal.getAmount(), BigDecimal::add);
        }
        for (Map.Entry<Long, BigDecimal> total : totals.entrySet()) {
            Preconditions.checkError(customers.increaseWithdrawTotal(
                            total.getKey(), total.getValue()),
                    messages.get("system.withdrawal.total.update.failed"));
        }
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
