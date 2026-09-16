package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

/** 使用当前支付通道配置查询 Mch 余额的请求。 */
@Value
public class MchBalanceQueryRequest {
    /** Existing channel identity for local diagnostics; never sent to the Provider. */
    Long paymentChannelId;
    PaymentQueryConfig config;

    public MchBalanceQueryRequest(PaymentQueryConfig config) {
        this(null, config);
    }

    public MchBalanceQueryRequest(Long paymentChannelId, PaymentQueryConfig config) {
        this.paymentChannelId = paymentChannelId;
        this.config = config;
    }
}
