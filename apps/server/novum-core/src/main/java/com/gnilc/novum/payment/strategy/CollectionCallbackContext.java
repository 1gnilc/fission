package com.gnilc.novum.payment.strategy;

import java.math.BigDecimal;
import java.time.Instant;

public record CollectionCallbackContext(
        CollectionChannelConfig config,
        String transactionNo,
        BigDecimal amount,
        Instant initiatedAt,
        String providerTransactionNo) {
}
