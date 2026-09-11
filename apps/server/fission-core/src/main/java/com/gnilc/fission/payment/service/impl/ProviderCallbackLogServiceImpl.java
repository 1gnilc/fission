package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.PaymentTransactionNumbers;
import com.gnilc.fission.payment.dao.ProviderCallbackLogDao;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.dto.ProviderCallbackLogPageDto;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackPayloadVo;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProviderCallbackLogServiceImpl
        extends ServiceImpl<ProviderCallbackLogDao, ProviderCallbackLogBo>
        implements ProviderCallbackLogService {
    private final I18nMessageService i18nMessageService;
    private final PaymentSubTransactionService paymentSubTransactionService;

    public ProviderCallbackLogServiceImpl(
            I18nMessageService i18nMessageService,
            PaymentSubTransactionService paymentSubTransactionService) {
        this.i18nMessageService = i18nMessageService;
        this.paymentSubTransactionService = paymentSubTransactionService;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean appendIndependent(ProviderCallbackLogBo log) {
        return save(log);
    }

    @Override
    public PageResult<ProviderCallbackLogVo> getPage(
            ProviderCallbackLogPageDto dto) {
        Preconditions.checkArgument(dto != null
                        && PaymentTransactionNumbers.isValidFormat(dto.getTransactionNo()),
                i18nMessageService.get("system.payment.callbackLog.query.invalid"));
        IPage<?> requested = dto.getPage();
        long pageSize = Math.min(requested.getSize(), 100L);
        IPage<ProviderCallbackLogBo> page = lambdaQuery()
                .eq(ProviderCallbackLogBo::getTransactionNo, dto.getTransactionNo())
                .orderByDesc(ProviderCallbackLogBo::getCreateTime)
                .orderByDesc(ProviderCallbackLogBo::getId)
                .page(new Page<>(requested.getCurrent(), pageSize));
        List<Long> subTransactionIds = page.getRecords().stream()
                .map(ProviderCallbackLogBo::getPaymentSubTransactionId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, PaymentSubTransactionBo> subTransactionById =
                subTransactionIds.isEmpty()
                        ? Map.of()
                        : paymentSubTransactionService.getByIds(
                                subTransactionIds)
                                .stream()
                                .collect(Collectors.toMap(
                                        PaymentSubTransactionBo::getId,
                                        Function.identity()));
        List<ProviderCallbackLogVo> rows = page.getRecords().stream()
                .map(log -> {
                    Long subTransactionId = log.getPaymentSubTransactionId();
                    return toVo(log, subTransactionId == null
                            ? null : subTransactionById.get(subTransactionId));
                })
                .toList();
        return PageResult.of(page, rows);
    }

    @Override
    public ProviderCallbackPayloadVo getPayload(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.payment.callbackLog.notFound"));
        ProviderCallbackLogBo log = getById(id);
        Preconditions.checkCondition(log != null,
                i18nMessageService.get("system.payment.callbackLog.notFound"));
        ProviderCallbackPayloadVo result = new ProviderCallbackPayloadVo();
        result.setId(log.getId());
        result.setPayload(log.getPayload());
        result.setContentType(log.getContentType());
        result.setTruncated(log.getTruncated());
        return result;
    }

    private ProviderCallbackLogVo toVo(
            ProviderCallbackLogBo log,
            PaymentSubTransactionBo subTransaction) {
        ProviderCallbackLogVo result = new ProviderCallbackLogVo();
        result.setId(log.getId());
        result.setPaymentSubTransactionId(log.getPaymentSubTransactionId());
        if (subTransaction != null) {
            result.setPaymentType(subTransaction.getPaymentType());
            result.setOutcome(subTransaction.getOutcome());
            result.setPaymentNo(subTransaction.getPaymentNo());
            result.setAmount(subTransaction.getAmount());
            result.setProviderAmount(subTransaction.getProviderAmount());
        }
        result.setCreateTime(log.getCreateTime());
        result.setTransactionNo(log.getTransactionNo());
        result.setContentType(log.getContentType());
        result.setResult(log.getResult());
        result.setMessage(log.getMessage());
        result.setHttpStatus(log.getHttpStatus());
        result.setTruncated(log.getTruncated());
        return result;
    }
}
