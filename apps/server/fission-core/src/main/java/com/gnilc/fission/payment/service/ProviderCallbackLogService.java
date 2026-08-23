package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.dto.ProviderCallbackLogPageDto;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackPayloadVo;

public interface ProviderCallbackLogService extends IService<ProviderCallbackLogBo> {
    boolean appendIndependent(ProviderCallbackLogBo log);

    PageResult<ProviderCallbackLogVo> getPage(ProviderCallbackLogPageDto dto);

    ProviderCallbackPayloadVo getPayload(Long id);
}
