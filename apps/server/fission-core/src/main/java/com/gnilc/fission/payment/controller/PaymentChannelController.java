package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.entity.vo.MchBalanceQueryVo;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentQueryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payment-channel")
public class PaymentChannelController {
    private final PaymentChannelService paymentChannelService;
    private final PaymentQueryService paymentQueryService;

    public PaymentChannelController(
            PaymentChannelService paymentChannelService,
            PaymentQueryService paymentQueryService) {
        this.paymentChannelService = paymentChannelService;
        this.paymentQueryService = paymentQueryService;
    }

    @PostMapping("/list")
    public R<List<PaymentChannelVo>> getList() {
        return R.success(paymentChannelService.getList());
    }

    @PostMapping("/info/{id}")
    public R<PaymentChannelVo> getDetail(@PathVariable("id") Long id) {
        return R.success(paymentChannelService.getDetail(id));
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody PaymentChannelDto dto) {
        return R.success(paymentChannelService.create(dto));
    }

    @PostMapping("/update/{id}")
    public R<?> update(
            @PathVariable("id") Long id,
            @RequestBody PaymentChannelDto dto) {
        paymentChannelService.update(id, dto);
        return R.success();
    }

    @PostMapping("/query-mch-balance/{id}")
    public R<MchBalanceQueryVo> queryMchBalance(
            @PathVariable("id") Long id) {
        return R.success(paymentQueryService.queryMchBalance(id));
    }
}
