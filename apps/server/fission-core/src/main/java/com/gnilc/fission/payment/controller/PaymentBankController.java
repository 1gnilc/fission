package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankSynchronizationVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankOptionVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;
import com.gnilc.fission.payment.service.PaymentBankService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payment-bank")
public class PaymentBankController {
    private final PaymentBankService paymentBankService;

    public PaymentBankController(PaymentBankService paymentBankService) {
        this.paymentBankService = paymentBankService;
    }

    @PostMapping("/list")
    public R<List<PaymentBankVo>> getList() {
        return R.success(paymentBankService.getList());
    }

    @PostMapping("/page")
    public R<PageResult<PaymentBankVo>> getPage(
            @RequestBody PaymentBankPageDto dto) {
        return R.success(paymentBankService.getPage(dto));
    }

    @PostMapping("/enabled/page")
    public R<PageResult<PaymentBankOptionVo>> getEnabledPage(
            @RequestBody PaymentBankPageDto dto) {
        return R.success(paymentBankService.getEnabledOptionsPage(dto));
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody PaymentBankDto dto) {
        return R.success(paymentBankService.create(dto));
    }

    @PostMapping("/import")
    public R<PaymentBankImportVo> importBanks(
            @RequestBody PaymentBankImportDto dto) {
        return R.success(paymentBankService.importBanks(dto));
    }

    @PostMapping("/synchronize")
    public R<PaymentBankSynchronizationVo> synchronizeBanks() {
        return R.success(paymentBankService.synchronizeBanks());
    }

    @PostMapping("/update/{id}")
    public R<?> update(
            @PathVariable("id") Long id,
            @RequestBody PaymentBankDto dto) {
        paymentBankService.update(id, dto);
        return R.success();
    }
}
