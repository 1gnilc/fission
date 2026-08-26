package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.math.BigDecimal;

/** Router 根据本地 Payment Transaction 构造的代收 Callback 绑定事实。 */
@Value
public class CollectionCallbackContext {
    Long paymentTransactionId;
    CollectionCallbackConfig config;
    String transactionNo;
    BigDecimal amount;
    String providerTransactionNo;
}
