package com.gnilc.fission.payment.entity.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PaymentBankImportMode {
    NORMAL("normal"),
    OVERWRITE("overwrite");

    private final String value;

    PaymentBankImportMode(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static PaymentBankImportMode fromValue(String value) {
        for (PaymentBankImportMode mode : values()) {
            if (mode.value.equals(value)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Bank Import mode");
    }
}
