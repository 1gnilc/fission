package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.payment.entity.dto.PaymentTransactionPageDto;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionVo;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payment-transaction")
public class PaymentTransactionController {
    private final PaymentTransactionService paymentTransactionService;

    public PaymentTransactionController(PaymentTransactionService paymentTransactionService) {
        this.paymentTransactionService = paymentTransactionService;
    }

    @PostMapping("/page")
    public R<PageResult<PaymentTransactionVo>> getPage(
            @RequestBody PaymentTransactionPageDto dto) {
        return R.success(paymentTransactionService.getPage(dto));
    }

    @PostMapping("/data/{id}")
    public R<PaymentTransactionDataVo> getData(
            @PathVariable("id") Long id,
            HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL,
                "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
        return R.success(paymentTransactionService.getData(id));
    }
}
