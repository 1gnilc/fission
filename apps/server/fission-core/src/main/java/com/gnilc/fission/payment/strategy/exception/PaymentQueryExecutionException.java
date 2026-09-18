package com.gnilc.fission.payment.strategy.exception;

/** 查询请求、传输、协议、验签、订单绑定或结果映射失败。 */
public final class PaymentQueryExecutionException
        extends PaymentQueryException {
    public PaymentQueryExecutionException(
            String diagnostic,
            Throwable cause) {
        super(diagnostic, cause);
    }
}
