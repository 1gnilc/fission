package com.gnilc.novum.deposit.controller;

import com.gnilc.novum.deposit.callback.PaymentCallbackHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/** 无应用响应包装的公开 Provider callback 入口。 */
@RestController
@RequestMapping("/payment/callback")
public class PaymentCallbackController {
    private final PaymentCallbackHandler callbackHandler;

    public PaymentCallbackController(PaymentCallbackHandler callbackHandler) {
        this.callbackHandler = callbackHandler;
    }

    @PostMapping("/{txnId}")
    public void callback(
            @PathVariable("txnId") String txnId,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        callbackHandler.handle(txnId, request, response);
    }
}
