package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.net.URI;

/** 代收发起成功结果；不存在空值或失败状态分支。 */
@Value
public class CollectionInitiationResult {
    URI checkoutUrl;
    String providerTransactionNo;
}
