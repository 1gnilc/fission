package com.gnilc.fission.payment.strategy;

import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/** 使用原 Payment Transaction Snapshot 查询代付订单的请求。 */
@Value
public class TransferOrderQueryRequest {
    TransferChannelConfig config;
    String transactionNo;
    BigDecimal amount;
    Instant initiatedAt;
    String providerTransactionNo;
}
