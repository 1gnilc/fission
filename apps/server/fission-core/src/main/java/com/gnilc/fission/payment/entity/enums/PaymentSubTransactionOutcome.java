package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Final business outcome carried by a Payment Sub-Transaction. */
public enum PaymentSubTransactionOutcome {
    SUCCEEDED("SUCCEEDED"),
    FAILED("FAILED");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentSubTransactionOutcome(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentSubTransactionOutcome fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentSubTransactionOutcome outcome : values()) {
            if (outcome.value.equals(value)) {
                return outcome;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Sub-Transaction outcome");
    }
}
