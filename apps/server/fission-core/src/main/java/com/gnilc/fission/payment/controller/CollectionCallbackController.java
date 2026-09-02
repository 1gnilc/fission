package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.callback.CollectionCallbackRouter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/provider-callback/collection")
public class CollectionCallbackController {
    private final CollectionCallbackRouter collectionCallbackRouter;

    public CollectionCallbackController(CollectionCallbackRouter collectionCallbackRouter) {
        this.collectionCallbackRouter = collectionCallbackRouter;
    }

    @RequestMapping(
            value = "/{transactionNo}",
            method = {RequestMethod.GET, RequestMethod.POST})
    public void handle(
            @PathVariable("transactionNo") String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response) {
        collectionCallbackRouter.handle(transactionNo, request, response);
    }
}
