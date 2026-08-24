package com.gnilc.fission.payment;

import java.nio.charset.StandardCharsets;

public final class PaymentTransactionDataRules {
    public static final int MAX_BYTES = 64 * 1024;

    private PaymentTransactionDataRules() {
    }

    public static void requireRequest(String data) {
        if (data == null
                || data.isEmpty()
                || data.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "Payment Transaction Request Data is invalid");
        }
    }

    public static void requireResponse(String data) {
        if (data == null
                || data.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException(
                    "Payment Transaction Response Data is invalid");
        }
    }
}
