package com.gnilc.fission.payment.strategy.exception;

/** 当前 Provider 或配置不支持调用方请求的查询能力，在外呼前失败。 */
public final class UnsupportedPaymentQueryException
        extends PaymentQueryException {
    public UnsupportedPaymentQueryException() {
        super("PAYMENT_QUERY_UNSUPPORTED", null);
    }
}
