package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

/** 代收回调验签及商户绑定所需的交易快照配置。 */
@Value
public class CollectionCallbackConfig {
    /** 本地交易快照中的商户 ID，用于验证回调归属。 */
    String mchId;
    /** 本地交易快照中的对应操作密钥，用于回调验签，字符串表示中隐藏。 */
    String secret;

    @Override
    public String toString() {
        return "CollectionCallbackConfig[mchId=[REDACTED], secret=[REDACTED]]";
    }
}
