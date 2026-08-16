package com.gnilc.novum.deposit.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Provider callback 的最终处理结果。 */
public enum PaymentCallbackResult {
    COMPLETED("COMPLETED"),
    DUPLICATE("DUPLICATE"),
    REJECTED("REJECTED"),
    ERROR("ERROR");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentCallbackResult(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentCallbackResult fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentCallbackResult result : values()) {
            if (result.value.equals(value)) {
                return result;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Callback result");
    }
}
