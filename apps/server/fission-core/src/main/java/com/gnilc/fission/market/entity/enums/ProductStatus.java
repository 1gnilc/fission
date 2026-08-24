package com.gnilc.fission.market.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

@Getter
public enum ProductStatus {
    ENABLED("ENABLED"),
    DISABLED("DISABLED");

    @EnumValue
    @JsonValue
    private final String value;

    ProductStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static ProductStatus fromValue(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(status -> status.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported Product status: " + value));
    }
}
