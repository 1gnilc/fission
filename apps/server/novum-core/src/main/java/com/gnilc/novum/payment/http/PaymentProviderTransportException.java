package com.gnilc.novum.payment.http;

public class PaymentProviderTransportException extends RuntimeException {
    public PaymentProviderTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}
