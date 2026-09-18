package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

/** 使用当前通道配置查询商户余额的请求。 */
@Value
public class MchBalanceQueryRequest {
    /** 已有支付通道 ID，仅用于本地诊断，不发送给 Provider；便捷构造时可为 {@code null}。 */
    Long paymentChannelId;
    /** 当前通道商户身份及余额查询配置；未配置时可为 {@code null}，由协议实现报告不支持。 */
    PaymentQueryConfig config;

    public MchBalanceQueryRequest(PaymentQueryConfig config) {
        this(null, config);
    }

    public MchBalanceQueryRequest(Long paymentChannelId, PaymentQueryConfig config) {
        this.paymentChannelId = paymentChannelId;
        this.config = config;
    }
}
