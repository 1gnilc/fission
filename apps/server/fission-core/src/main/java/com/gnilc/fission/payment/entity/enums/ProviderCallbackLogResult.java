package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum ProviderCallbackLogResult {
    APPLIED("APPLIED"),
    DUPLICATE("DUPLICATE"),
    INVALID("INVALID"),
    OUTCOME_CONFLICT("OUTCOME_CONFLICT"),
    PROCESSING_FAILED("PROCESSING_FAILED");

    @EnumValue
    @JsonValue
    private final String value;

    ProviderCallbackLogResult(String value) {
        this.value = value;
    }

    @JsonCreator
    public static ProviderCallbackLogResult fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (ProviderCallbackLogResult result : values()) {
            if (result.value.equals(value)) {
                return result;
            }
        }
        throw new IllegalArgumentException("Unsupported Provider Callback Log Result");
    }
}
