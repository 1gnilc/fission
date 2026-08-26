package com.gnilc.fission.payment.strategy.collection;

import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/** 使用交易快照订单事实和当前通道配置查询代收订单的请求。 */
@Value
public class CollectionOrderQueryRequest {
    PaymentQueryConfig config;
    String transactionNo;
    BigDecimal amount;
    Instant initiatedAt;
    String providerTransactionNo;
}
