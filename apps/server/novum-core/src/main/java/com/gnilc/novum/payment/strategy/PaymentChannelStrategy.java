package com.gnilc.novum.payment.strategy;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public interface PaymentChannelStrategy {
    PaymentProvider provider();

    CollectionInitiationResult initiateCollection(CollectionInitiationRequest request);

    TransferInitiationResult initiateTransfer(TransferInitiationRequest request);

    void handleCollectionCallback(
            CollectionCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException;

    void handleTransferCallback(
            TransferCallbackContext context,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException;
}
