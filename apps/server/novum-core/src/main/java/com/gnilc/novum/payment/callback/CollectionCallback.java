package com.gnilc.novum.payment.callback;

import java.math.BigDecimal;

public record CollectionCallback(
        String transactionNo,
        String providerTransactionNo,
        BigDecimal collectionAmount,
        BigDecimal collectedAmount,
        CollectionOutcome outcome) {
}
