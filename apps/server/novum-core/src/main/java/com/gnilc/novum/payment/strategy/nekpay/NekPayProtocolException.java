package com.gnilc.novum.payment.strategy.nekpay;

final class NekPayProtocolException extends RuntimeException {
    NekPayProtocolException(String message) {
        super(message);
    }

    NekPayProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
