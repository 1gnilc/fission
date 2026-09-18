package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.net.URI;

/** 本次代付请求及同步响应的执行配置；包含 Suppay 专用的同步响应验签密钥。 */
@Value
public class TransferChannelConfig {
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
    /** 仅 Suppay 代付同步响应验签使用的代收密钥，构造请求时从当前通道读取；不用于代付请求签名或回调验签。 */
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
