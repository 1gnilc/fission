package com.gnilc.fission.market.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

@Getter
public enum ProductLedgerType {
    EARNING(1, "EARNING"),
    TRANSFER_IN(2, "TRANSFER_IN"),
    TRANSFER_OUT(3, "TRANSFER_OUT");

    @EnumValue
    private final int value;
    @JsonValue
    private final String jsonValue;

    ProductLedgerType(int value, String jsonValue) {
        this.value = value;
        this.jsonValue = jsonValue;
    }

    @JsonCreator
    public static ProductLedgerType fromJsonValue(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(type -> type.jsonValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported Product ledger type: " + value));
    }
}
