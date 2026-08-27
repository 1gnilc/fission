package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.net.URI;

/** 代付请求固定使用的通道执行配置，日志输出会隐藏 Secret。 */
@Value
public class TransferChannelConfig {
    String mchId;
    String appId;
    String providerChannelCode;
    URI endpoint;
    String secret;

    public TransferChannelConfig(
            String mchId,
            String providerChannelCode,
            URI endpoint,
            String secret) {
        this(mchId, null, providerChannelCode, endpoint, secret);
    }

    public TransferChannelConfig(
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
        return "TransferChannelConfig[mchId=" + mchId
                + ", appId=" + appId
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]]";
    }
}
