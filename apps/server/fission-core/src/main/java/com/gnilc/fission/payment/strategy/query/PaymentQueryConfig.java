package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

import java.net.URI;

/** 辅助查询执行配置：订单身份沿用交易快照，查询地址和密钥读取当前通道。 */
@Value
public class PaymentQueryConfig {
    /** 订单查询取交易商户快照，商户余额查询取当前通道商户 ID。 */
    String mchId;
    /** 订单查询取交易应用 ID 快照，商户余额查询取当前通道值；非 SHPay 时可为空。 */
    String appId;
    /** 订单查询取交易通道代码快照，商户余额查询取当前通道值；SHPay 时可为空。 */
    String providerChannelCode;
    /** 执行查询时从当前通道读取的对应查询地址。 */
    URI endpoint;
    /** 执行查询时从当前通道读取的对应查询密钥，字符串表示中隐藏。 */
    String secret;

    public PaymentQueryConfig(
            String mchId,
            String providerChannelCode,
            URI endpoint,
            String secret) {
        this(mchId, null, providerChannelCode, endpoint, secret);
    }

    public PaymentQueryConfig(
            String mchId,
            String appId,
            String providerChannelCode,
            URI endpoint,
            String secret) {
        this.mchId = mchId;
        this.appId = appId;
        this.providerChannelCode = providerChannelCode;
        this.endpoint = endpoint;
        this.secret = secret;
    }

    @Override
    public String toString() {
        return "PaymentQueryConfig[mchId=[REDACTED]"
                + ", appId=" + appId
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]]";
    }
}
