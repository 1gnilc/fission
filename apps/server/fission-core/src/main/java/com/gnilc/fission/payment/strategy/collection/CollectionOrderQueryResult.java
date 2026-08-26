package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.math.BigDecimal;

/** 验签并绑定成功后的 Provider 代收订单事实。 */
@Value
public class CollectionOrderQueryResult {
    CollectionOrderStatus status;
    String providerTransactionNo;
    BigDecimal originalAmount;
    BigDecimal paidAmount;
}
