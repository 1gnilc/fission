package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.net.URI;

/** 代付请求及同步响应使用的通道执行配置，日志输出会隐藏 Secret。 */
@Value
public class TransferChannelConfig {
    String mchId;
    String appId;
    String providerChannelCode;
    URI endpoint;
    /** 代付请求使用的代付密钥。 */
    String secret;
    /** Suppay 代付同步响应使用的代收密钥；其他 Provider 不使用。 */
    String collectionSecret;

    public TransferChannelConfig(
            String mchId,
            String providerChannelCode,
            URI endpoint,
            String secret) {
        this(mchId, null, providerChannelCode, endpoint, secret, null);
    }

    public TransferChannelConfig(
            String mchId,
            String providerChannelCode,
            URI endpoint,
            String secret,
            String collectionSecret) {
        this(mchId, null, providerChannelCode, endpoint, secret,
                collectionSecret);
    }

    public TransferChannelConfig(
            String mchId,
            String appId,
            String providerChannelCode,
            URI endpoint,
            String secret) {
        this(mchId, appId, providerChannelCode, endpoint, secret, null);
    }

    public TransferChannelConfig(
            String mchId,
            String appId,
            String providerChannelCode,
            URI endpoint,
            String secret,
            String collectionSecret) {
        this.mchId = mchId;
        this.appId = appId;
        this.providerChannelCode = providerChannelCode;
        this.endpoint = endpoint;
        this.secret = secret;
        this.collectionSecret = collectionSecret;
    }

    @Override
    public String toString() {
        return "TransferChannelConfig[mchId=" + mchId
                + ", appId=" + appId
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]"
                + ", collectionSecret=[REDACTED]]";
    }
}
