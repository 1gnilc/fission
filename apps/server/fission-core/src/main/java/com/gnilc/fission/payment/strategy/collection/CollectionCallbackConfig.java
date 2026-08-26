package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

/** 代收 Callback 验签所需的 Mch Snapshot，日志输出隐藏敏感字段。 */
@Value
public class CollectionCallbackConfig {
    String mchId;
    String secret;

    @Override
    public String toString() {
        return "CollectionCallbackConfig[mchId=[REDACTED], secret=[REDACTED]]";
    }
}
