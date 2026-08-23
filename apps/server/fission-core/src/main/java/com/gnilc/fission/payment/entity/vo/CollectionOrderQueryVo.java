package com.gnilc.fission.payment.entity.vo;

import com.gnilc.fission.payment.strategy.CollectionOrderStatus;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

@Value
public class CollectionOrderQueryVo {
    CollectionOrderStatus status;
    String providerTransactionNo;
    BigDecimal originalAmount;
    BigDecimal paidAmount;
    Instant queriedAt;
}
