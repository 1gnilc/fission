package com.gnilc.fission.payment.strategy;

import lombok.Value;

import java.net.URI;

/** 代付请求固定使用的通道执行配置，日志输出会隐藏 Secret。 */
@Value
public class TransferChannelConfig {
    String mchId;
    String providerChannelCode;
    URI endpoint;
    String secret;

    @Override
    public String toString() {
        return "TransferChannelConfig[mchId=" + mchId
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]]";
    }
}
