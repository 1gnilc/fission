package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum PaymentOperation {
    COLLECTION("COLLECTION"),
    TRANSFER("TRANSFER");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentOperation(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentOperation fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentOperation operation : values()) {
            if (operation.value.equals(value)) {
                return operation;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Operation");
    }
}
