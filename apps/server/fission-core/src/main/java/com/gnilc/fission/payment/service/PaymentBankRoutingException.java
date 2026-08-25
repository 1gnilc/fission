package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;

/** Indicates that a caller bypassed Payment Bank compatibility checks. */
public class PaymentBankRoutingException extends IllegalStateException {
    private final Long paymentBankId;
    private final PaymentProvider provider;

    public PaymentBankRoutingException(
            Long paymentBankId, PaymentProvider provider) {
        super("Payment Bank routing is unavailable");
        this.paymentBankId = paymentBankId;
        this.provider = provider;
    }

    public Long getPaymentBankId() {
        return paymentBankId;
    }

    public PaymentProvider getProvider() {
        return provider;
    }
}
