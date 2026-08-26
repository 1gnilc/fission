package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.math.BigDecimal;

/** Router 根据本地 Payment Transaction 构造的代付 Callback 绑定事实。 */
@Value
public class TransferCallbackContext {
    Long paymentTransactionId;
    TransferCallbackConfig config;
    String transactionNo;
    BigDecimal amount;
    String providerTransactionNo;
}
