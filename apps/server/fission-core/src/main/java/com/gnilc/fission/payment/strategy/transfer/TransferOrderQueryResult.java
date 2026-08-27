package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.math.BigDecimal;

/** 验签并绑定成功后的 Provider 代付订单事实。 */
@Value
public class TransferOrderQueryResult {
    TransferOrderStatus status;
    String providerTransactionNo;
    BigDecimal transferAmount;
}
