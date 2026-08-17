package com.gnilc.novum.payment.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.payment.entity.dto.PaymentChannelDto;
import com.gnilc.novum.payment.entity.vo.PaymentChannelVo;
import com.gnilc.novum.payment.service.PaymentChannelService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payment-channel")
public class PaymentChannelController {
    private final PaymentChannelService channels;

    public PaymentChannelController(PaymentChannelService channels) {
        this.channels = channels;
    }

    @PostMapping("/list")
    public R<List<PaymentChannelVo>> getList() {
        return R.success(channels.getList());
    }

    @PostMapping("/info/{id}")
    public R<PaymentChannelVo> getDetail(@PathVariable("id") Long id) {
        return R.success(channels.getDetail(id));
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody PaymentChannelDto dto) {
        return R.success(channels.create(dto));
    }

    @PostMapping("/update/{id}")
    public R<?> update(
            @PathVariable("id") Long id,
            @RequestBody PaymentChannelDto dto) {
        channels.update(id, dto);
        return R.success();
    }
}
