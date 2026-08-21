package com.gnilc.novum.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.payment.entity.dto.ProviderCallbackLogPageDto;
import com.gnilc.novum.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.novum.payment.entity.vo.ProviderCallbackPayloadVo;
import com.gnilc.novum.payment.service.ProviderCallbackLogService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/provider-callback-log")
public class ProviderCallbackLogController {
    private final ProviderCallbackLogService providerCallbackLogService;

    public ProviderCallbackLogController(ProviderCallbackLogService providerCallbackLogService) {
        this.providerCallbackLogService = providerCallbackLogService;
    }

    @PostMapping("/page")
    public R<PageResult<ProviderCallbackLogVo>> getPage(
            @RequestBody ProviderCallbackLogPageDto dto) {
        return R.success(providerCallbackLogService.getPage(dto));
    }

    @PostMapping("/payload/{id}")
    public R<ProviderCallbackPayloadVo> getPayload(@PathVariable("id") Long id) {
        return R.success(providerCallbackLogService.getPayload(id));
    }
}
