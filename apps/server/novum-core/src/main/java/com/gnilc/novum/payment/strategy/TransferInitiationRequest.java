package com.gnilc.novum.payment.strategy;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

public record TransferInitiationRequest(
        TransferChannelConfig config,
        String transactionNo,
        BigDecimal amount,
        Instant initiatedAt,
        URI callbackUrl,
        String description,
        TransferRecipient recipient) {
    public TransferInitiationRequest {
        if (config == null
                || !isAbsolute(config.endpoint())
                || !isAbsolute(callbackUrl)
                || recipient == null
                || amount == null
                || amount.signum() <= 0
                || initiatedAt == null
                || isAnyBlank(
                config.mchId(),
                config.providerChannelCode(),
                config.secret(),
                transactionNo,
                description,
                recipient.bankCode(),
                recipient.accountHolder(),
                recipient.accountNumber())) {
            throw new IllegalArgumentException("Transfer request is invalid");
        }
    }

    private static boolean isAbsolute(URI value) {
        return value != null && value.isAbsolute() && value.getHost() != null;
    }

    private static boolean isAnyBlank(String... values) {
        for (String value : values) {
            if (value == null || value.isBlank()) {
                return true;
            }
        }
        return false;
    }
}
