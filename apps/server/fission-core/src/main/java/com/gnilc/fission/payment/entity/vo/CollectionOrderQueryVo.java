package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

@Value
public class CollectionOrderQueryVo {
    CollectionOrderStatus status;
    String providerTransactionNo;
    @FormatBigDecimal
    BigDecimal originalAmount;
    @FormatBigDecimal
    BigDecimal paidAmount;
    Instant queriedAt;
}
