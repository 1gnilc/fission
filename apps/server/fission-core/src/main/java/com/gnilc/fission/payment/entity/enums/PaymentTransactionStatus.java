package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** Payment Transaction 生命周期状态。 */
@Getter
public enum PaymentTransactionStatus {
    IN_PROGRESS("IN_PROGRESS"),
    COMPLETED("COMPLETED"),
    FAILED("FAILED"),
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
        throw new IllegalArgumentException("Unsupported Payment Transaction Status");
    }
}
