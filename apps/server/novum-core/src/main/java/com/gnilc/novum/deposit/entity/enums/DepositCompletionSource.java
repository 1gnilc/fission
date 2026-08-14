package com.gnilc.novum.deposit.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Deposit Completion 来源。 */
public enum DepositCompletionSource {
    PROVIDER("PROVIDER"),
    ADMIN("ADMIN");

    @EnumValue
    @JsonValue
    private final String value;

    DepositCompletionSource(String value) {
        this.value = value;
    }

    @JsonCreator
    public static DepositCompletionSource fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (DepositCompletionSource source : values()) {
            if (source.value.equals(value)) {
                return source;
            }
        }
        throw new IllegalArgumentException("Unsupported Deposit Completion source");
    }
}
