package com.gnilc.novum.payment.entity.vo;

import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

@Value
public class MchBalanceQueryVo {
    BigDecimal totalAmount;
    BigDecimal frozenAmount;
    BigDecimal availableAmount;
    Instant queriedAt;
}
