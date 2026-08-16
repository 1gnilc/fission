package com.gnilc.novum.deposit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.deposit.dao.DepositDao;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.novum.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.novum.deposit.entity.dto.PaymentCallbackLogPageDto;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.novum.deposit.entity.vo.AdminDepositVo;
import com.gnilc.novum.deposit.entity.vo.PaymentCallbackLogVo;
import com.gnilc.novum.deposit.entity.vo.PaymentCallbackPayloadVo;
import com.gnilc.novum.utils.DecimalRules;
import com.gnilc.novum.utils.IdUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/** Admin Deposit 只读聚合、手工完成与 Callback Log 查询。 */
@Service
public class DepositAdministrationService {
    private final DepositDao depositDao;
    private final DepositRecordService deposits;
    private final DepositCompletionService completion;
    private final PaymentCallbackLogService callbackLogs;
    private final I18nMessageService messages;

    public DepositAdministrationService(
            DepositDao depositDao,
            DepositRecordService deposits,
            DepositCompletionService completion,
            PaymentCallbackLogService callbackLogs,
            I18nMessageService messages) {
        this.depositDao = depositDao;
        this.deposits = deposits;
        this.completion = completion;
        this.callbackLogs = callbackLogs;
        this.messages = messages;
    }

    public PageResult<AdminDepositVo> getPage(AdminDepositPageDto dto) {
        validateQuery(dto);
        IPage<?> requested = dto.getPage();
        IPage<AdminDepositVo> page = depositDao.selectAdminPage(
                new Page<>(requested.getCurrent(), requested.getSize()), dto);
        return PageResult.of(page);
    }

    public AdminDepositDetailVo getDetail(String txnId) {
        Preconditions.checkArgument(IdUtils.isValidTxnId(txnId),
                messages.get("system.deposit.notFound"));
        AdminDepositDetailVo result = depositDao.selectAdminDetail(txnId);
        Preconditions.checkCondition(result != null,
                messages.get("system.deposit.notFound"));
        return result;
    }

    public void complete(String txnId, DepositCompletionDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.completion.required"));
        DepositBo deposit = deposits.getByTxnId(txnId, false);
        Preconditions.checkCondition(deposit != null,
                messages.get("system.deposit.notFound"));
        completion.complete(new DepositCompletionCommand(
                txnId,
                deposit.getPrincipal(),
                DepositCompletionSource.ADMIN,
                dto.getReason()));
    }

    public PageResult<PaymentCallbackLogVo> getCallbackLogPage(
            PaymentCallbackLogPageDto dto) {
        Preconditions.checkArgument(dto != null && IdUtils.isValidTxnId(dto.getTxnId()),
                messages.get("system.deposit.callbackLog.query.invalid"));
        IPage<?> requested = dto.getPage();
        long pageSize = Math.min(requested.getSize(), 100L);
        IPage<PaymentCallbackLogBo> page = callbackLogs.lambdaQuery()
                .eq(PaymentCallbackLogBo::getTxnId, dto.getTxnId())
                .orderByDesc(PaymentCallbackLogBo::getCreateTime)
                .orderByDesc(PaymentCallbackLogBo::getId)
                .page(new Page<>(requested.getCurrent(), pageSize));
        List<PaymentCallbackLogVo> rows = page.getRecords().stream()
                .map(this::toCallbackLogVo)
                .toList();
        return PageResult.of(page, rows);
    }

    public PaymentCallbackPayloadVo getCallbackPayload(Long callbackLogId) {
        Preconditions.checkArgument(callbackLogId != null && callbackLogId > 0,
                messages.get("system.deposit.callbackLog.notFound"));
        PaymentCallbackLogBo log = callbackLogs.getById(callbackLogId);
        Preconditions.checkCondition(log != null,
                messages.get("system.deposit.callbackLog.notFound"));
        PaymentCallbackPayloadVo result = new PaymentCallbackPayloadVo();
        result.setId(log.getId());
        result.setRawBody(log.getRawBody());
        result.setTruncated(log.getTruncated());
        return result;
    }

    private void validateQuery(AdminDepositPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                messages.get("system.customer.phone.complete.required"));
        validateAmount(dto.getPrincipalMin());
        validateAmount(dto.getPrincipalMax());
        Preconditions.checkArgument(dto.getPrincipalMin() == null
                        || dto.getPrincipalMax() == null
                        || dto.getPrincipalMax().compareTo(dto.getPrincipalMin()) >= 0,
                messages.get("system.deposit.principal.range.invalid"));
    }

    private void validateAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount == null
                        || amount.signum() >= 0
                        && DecimalRules.hasAtMostTwoDecimalPlaces(amount),
                messages.get("system.deposit.principal.range.invalid"));
    }

    private PaymentCallbackLogVo toCallbackLogVo(PaymentCallbackLogBo log) {
        PaymentCallbackLogVo result = new PaymentCallbackLogVo();
        result.setId(log.getId());
        result.setCreateTime(log.getCreateTime());
        result.setTxnId(log.getTxnId());
        result.setResult(log.getResult());
        result.setMessage(log.getMessage());
        result.setClientIp(log.getClientIp());
        result.setHttpStatus(log.getHttpStatus());
        result.setTruncated(log.getTruncated());
        return result;
    }
}
