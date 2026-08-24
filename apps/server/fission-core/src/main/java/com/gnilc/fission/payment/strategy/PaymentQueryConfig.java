package com.gnilc.fission.payment.strategy;

import lombok.Value;

import java.net.URI;

/** Provider Query 执行配置；各字段的事实来源由应用编排层决定。 */
@Value
public class PaymentQueryConfig {
    String mchId;
    String providerChannelCode;
    URI endpoint;
    String secret;

    @Override
    public String toString() {
        return "PaymentQueryConfig[mchId=[REDACTED]"
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]]";
    }
}
