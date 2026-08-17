package com.gnilc.novum.payment.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.payment.dao.ProviderCallbackLogDao;
import com.gnilc.novum.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.novum.payment.entity.dto.ProviderCallbackLogPageDto;
import com.gnilc.novum.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.novum.payment.entity.vo.ProviderCallbackPayloadVo;
import com.gnilc.novum.payment.service.ProviderCallbackLogService;
import com.gnilc.novum.utils.IdUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProviderCallbackLogServiceImpl
        extends ServiceImpl<ProviderCallbackLogDao, ProviderCallbackLogBo>
        implements ProviderCallbackLogService {
    private final I18nMessageService messages;

    public ProviderCallbackLogServiceImpl(I18nMessageService messages) {
        this.messages = messages;
    }

    @Override
    @Transactional
    public boolean append(ProviderCallbackLogBo log) {
        return save(log);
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
                        && IdUtils.isValidTransactionNo(dto.getTransactionNo()),
                messages.get("system.payment.callbackLog.query.invalid"));
        IPage<?> requested = dto.getPage();
        long pageSize = Math.min(requested.getSize(), 100L);
        IPage<ProviderCallbackLogBo> page = lambdaQuery()
                .eq(ProviderCallbackLogBo::getTransactionNo, dto.getTransactionNo())
                .orderByDesc(ProviderCallbackLogBo::getCreateTime)
                .orderByDesc(ProviderCallbackLogBo::getId)
                .page(new Page<>(requested.getCurrent(), pageSize));
        List<ProviderCallbackLogVo> rows = page.getRecords().stream()
                .map(this::toVo)
                .toList();
        return PageResult.of(page, rows);
    }

    @Override
    public ProviderCallbackPayloadVo getPayload(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                messages.get("system.payment.callbackLog.notFound"));
        ProviderCallbackLogBo log = getById(id);
        Preconditions.checkCondition(log != null,
                messages.get("system.payment.callbackLog.notFound"));
        ProviderCallbackPayloadVo result = new ProviderCallbackPayloadVo();
        result.setId(log.getId());
        result.setPayload(log.getPayload());
        result.setContentType(log.getContentType());
        result.setTruncated(log.getTruncated());
        return result;
    }

    private ProviderCallbackLogVo toVo(ProviderCallbackLogBo log) {
        ProviderCallbackLogVo result = new ProviderCallbackLogVo();
        result.setId(log.getId());
        result.setCreateTime(log.getCreateTime());
        result.setTransactionNo(log.getTransactionNo());
        result.setContentType(log.getContentType());
        result.setResult(log.getResult());
        result.setMessage(log.getMessage());
        result.setClientIp(log.getClientIp());
        result.setHttpStatus(log.getHttpStatus());
        result.setTruncated(log.getTruncated());
        return result;
    }
}
