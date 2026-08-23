package com.gnilc.fission.payment.strategy.exception;

/** 人工辅助查询未能返回可信结果时的封闭异常族。 */
public abstract sealed class PaymentQueryException
        extends PaymentChannelException
        permits UnsupportedPaymentQueryException,
        PaymentOrderQueryRateLimitedException,
        PaymentQueryExecutionException {
    PaymentQueryException(String diagnostic, Throwable cause) {
        super(diagnostic, cause);
    }
}
