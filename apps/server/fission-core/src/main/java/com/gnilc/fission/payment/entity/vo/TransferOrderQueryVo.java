package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

@Value
public class TransferOrderQueryVo {
    TransferOrderStatus status;
    String providerTransactionNo;
    @FormatBigDecimal
    BigDecimal transferAmount;
    Instant queriedAt;
}
