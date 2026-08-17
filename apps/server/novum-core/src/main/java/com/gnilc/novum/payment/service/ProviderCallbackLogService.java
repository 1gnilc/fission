package com.gnilc.novum.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.novum.payment.entity.dto.ProviderCallbackLogPageDto;
import com.gnilc.novum.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.novum.payment.entity.vo.ProviderCallbackPayloadVo;

public interface ProviderCallbackLogService extends IService<ProviderCallbackLogBo> {
    boolean append(ProviderCallbackLogBo log);

    boolean appendIndependent(ProviderCallbackLogBo log);

    PageResult<ProviderCallbackLogVo> getPage(ProviderCallbackLogPageDto dto);

    ProviderCallbackPayloadVo getPayload(Long id);
}
