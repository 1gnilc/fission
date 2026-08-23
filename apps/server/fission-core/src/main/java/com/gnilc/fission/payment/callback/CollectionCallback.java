package com.gnilc.fission.payment.callback;

import lombok.Value;

import java.math.BigDecimal;

@Value
public class CollectionCallback {
    String transactionNo;
    String providerTransactionNo;
    BigDecimal collectionAmount;
    BigDecimal collectedAmount;
    CollectionOutcome outcome;
}
