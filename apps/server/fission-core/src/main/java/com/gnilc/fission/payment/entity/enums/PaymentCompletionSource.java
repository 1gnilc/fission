package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum PaymentCompletionSource {
    PROVIDER("PROVIDER"),
    ADMIN("ADMIN");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentCompletionSource(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentCompletionSource fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentCompletionSource source : values()) {
            if (source.value.equals(value)) {
                return source;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Completion Source");
    }
}
