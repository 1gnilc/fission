package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

import java.net.URI;

/** Provider Query 执行配置；各字段的事实来源由应用编排层决定。 */
@Value
public class PaymentQueryConfig {
    String mchId;
    String appId;
    String providerChannelCode;
    URI endpoint;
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
