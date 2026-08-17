package com.gnilc.novum.payment.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.payment.entity.dto.PaymentBankDto;
import com.gnilc.novum.payment.entity.vo.PaymentBankVo;
import com.gnilc.novum.payment.service.PaymentBankService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payment-bank")
public class PaymentBankController {
    private final PaymentBankService banks;

    public PaymentBankController(PaymentBankService banks) {
        this.banks = banks;
    }

    @PostMapping("/list")
    public R<List<PaymentBankVo>> getList() {
        return R.success(banks.getList(false));
    }

    @PostMapping("/enabled")
    public R<List<PaymentBankVo>> getEnabled() {
        return R.success(banks.getList(true));
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody PaymentBankDto dto) {
        return R.success(banks.create(dto));
    }

    @PostMapping("/update/{id}")
    public R<?> update(
            @PathVariable("id") Long id,
            @RequestBody PaymentBankDto dto) {
        banks.update(id, dto);
        return R.success();
    }
}
