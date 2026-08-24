package com.gnilc.fission.payment.entity.vo;

import com.gnilc.fission.payment.strategy.TransferOrderStatus;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

@Value
public class TransferOrderQueryVo {
    TransferOrderStatus status;
    String providerTransactionNo;
    BigDecimal transferAmount;
    Instant queriedAt;
}
