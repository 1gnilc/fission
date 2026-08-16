package com.gnilc.novum.deposit.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.deposit.entity.dto.PaymentCallbackLogPageDto;
import com.gnilc.novum.deposit.entity.vo.PaymentCallbackLogVo;
import com.gnilc.novum.deposit.entity.vo.PaymentCallbackPayloadVo;
import com.gnilc.novum.deposit.service.DepositAdministrationService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 独立授权的 Admin Payment Callback Log API。 */
@RestController
@RequestMapping("/payment-callback-log")
public class PaymentCallbackLogController {
    private final DepositAdministrationService depositAdministrationService;

    public PaymentCallbackLogController(
            DepositAdministrationService depositAdministrationService) {
        this.depositAdministrationService = depositAdministrationService;
    }

    @PostMapping("/page")
    public R<PageResult<PaymentCallbackLogVo>> getPage(
            @RequestBody PaymentCallbackLogPageDto dto) {
        return R.success(depositAdministrationService.getCallbackLogPage(dto));
    }

    @PostMapping("/payload/{id}")
    public R<PaymentCallbackPayloadVo> getPayload(@PathVariable("id") Long id) {
        return R.success(depositAdministrationService.getCallbackPayload(id));
    }
}
