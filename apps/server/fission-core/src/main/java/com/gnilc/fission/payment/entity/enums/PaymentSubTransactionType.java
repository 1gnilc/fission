package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Collection payment classification within one Payment Transaction. */
public enum PaymentSubTransactionType {
    INITIAL("INITIAL"),
    REPEAT("REPEAT");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentSubTransactionType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentSubTransactionType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentSubTransactionType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Sub-Transaction type");
    }
}
