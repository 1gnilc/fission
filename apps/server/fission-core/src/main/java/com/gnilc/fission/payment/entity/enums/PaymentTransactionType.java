package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum PaymentTransactionType {
    DEPOSIT("DEPOSIT"),
    WITHDRAWAL("WITHDRAWAL");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentTransactionType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentTransactionType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentTransactionType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Transaction Type");
    }
}
