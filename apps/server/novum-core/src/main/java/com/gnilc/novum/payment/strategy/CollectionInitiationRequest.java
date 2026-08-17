package com.gnilc.novum.payment.strategy;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

public record CollectionInitiationRequest(
        CollectionChannelConfig config,
        String transactionNo,
        BigDecimal amount,
        Instant initiatedAt,
        URI callbackUrl,
        URI redirectUrl,
        String description) {
}
