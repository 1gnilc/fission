package com.gnilc.fission.payment.strategy.exception;

/** 当前支付通道未实现调用方请求的查询能力。 */
public final class UnsupportedPaymentQueryException
        extends PaymentQueryException {
    public UnsupportedPaymentQueryException() {
        super("PAYMENT_QUERY_UNSUPPORTED", null);
    }
}
