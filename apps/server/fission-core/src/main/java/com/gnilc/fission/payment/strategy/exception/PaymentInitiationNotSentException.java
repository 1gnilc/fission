package com.gnilc.fission.payment.strategy.exception;

/** 本地请求合同校验失败，且可以证明尚未开始 Provider HTTP I/O。 */
public final class PaymentInitiationNotSentException
        extends PaymentInitiationException {
    public PaymentInitiationNotSentException(
            String diagnostic,
            Throwable cause) {
        super(diagnostic, cause);
    }
}
