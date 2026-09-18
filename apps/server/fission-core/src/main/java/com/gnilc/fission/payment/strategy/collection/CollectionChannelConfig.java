package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.net.URI;

/** 本次代收请求固定使用的通道执行快照。 */
@Value
public class CollectionChannelConfig {
    /** 本次交易执行快照中的 Provider 商户 ID。 */
    String mchId;
    /** 本次交易快照中的 SHPay 应用 ID；其他 Provider 可为 {@code null}。 */
    String appId;
    /** 本次交易快照中的 Provider 通道代码；SHPay 使用应用 ID 时为 {@code null}。 */
    String providerChannelCode;
    /** 本次交易执行快照中的发起地址。 */
    URI endpoint;
    /** 本次交易执行快照中的签名及验签密钥，不在字符串表示中暴露。 */
    String secret;

    public CollectionChannelConfig(
            String mchId,
            String providerChannelCode,
            URI endpoint,
            String secret) {
        this(mchId, null, providerChannelCode, endpoint, secret);
    }

    public CollectionChannelConfig(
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
        return "CollectionChannelConfig[mchId=" + mchId
                + ", appId=" + appId
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]]";
    }
}
