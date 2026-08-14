package com.gnilc.novum.deposit.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Payment Transaction 生命周期状态。 */
public enum PaymentTransactionStatus {
    IN_PROGRESS("IN_PROGRESS"),
    COMPLETED("COMPLETED"),
    CLOSED("CLOSED");

    @EnumValue
    @JsonValue
    private final String value;

    PaymentTransactionStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentTransactionStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentTransactionStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Transaction status");
    }
}
