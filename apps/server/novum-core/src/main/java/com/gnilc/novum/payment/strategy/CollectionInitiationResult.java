package com.gnilc.novum.payment.strategy;

import java.net.URI;

public record CollectionInitiationResult(
        URI checkoutUrl,
        String providerTransactionNo) {
}
