package com.gnilc.novum.payment.controller;

import com.gnilc.novum.payment.service.ProviderCallbackDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping("/provider-callback")
public class ProviderCallbackController {
    private final ProviderCallbackDispatcher callbacks;

    public ProviderCallbackController(ProviderCallbackDispatcher callbacks) {
        this.callbacks = callbacks;
    }

    @PostMapping("/collection/{transactionNo}")
    public void handleCollection(
            @PathVariable("transactionNo") String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        callbacks.handleCollection(transactionNo, request, response);
    }

    @PostMapping("/transfer/{transactionNo}")
    public void handleTransfer(
            @PathVariable("transactionNo") String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        callbacks.handleTransfer(transactionNo, request, response);
    }
}
