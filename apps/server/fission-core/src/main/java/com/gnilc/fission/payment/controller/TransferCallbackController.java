package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.callback.TransferCallbackRouter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/provider-callback/transfer")
public class TransferCallbackController {
    private final TransferCallbackRouter transferCallbackRouter;

    public TransferCallbackController(TransferCallbackRouter transferCallbackRouter) {
        this.transferCallbackRouter = transferCallbackRouter;
    }

    @RequestMapping(
            value = "/{transactionNo}",
            method = {RequestMethod.GET, RequestMethod.POST})
    public void handle(
            @PathVariable("transactionNo") String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) {
        transferCallbackRouter.handle(transactionNo, request, response);
    }
}
