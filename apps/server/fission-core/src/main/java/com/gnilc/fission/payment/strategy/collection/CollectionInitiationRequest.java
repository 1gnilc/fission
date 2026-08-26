package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

/** 发起代收所需的不可变交易事实和通道 Snapshot。 */
@Value
public class CollectionInitiationRequest {
    CollectionChannelConfig config;
    String transactionNo;
    BigDecimal amount;
    Instant initiatedAt;
    URI callbackUrl;
    URI redirectUrl;
    String description;
}
