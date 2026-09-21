package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

/** 代收 Callback 验证所需的商户和通道快照，日志输出隐藏敏感字段。 */
@Value
public class CollectionCallbackConfig {
    String mchId;
    String providerChannelCode;
    String secret;

    @Override
    public String toString() {
        return "CollectionCallbackConfig[mchId=[REDACTED], secret=[REDACTED]]";
    }
}
