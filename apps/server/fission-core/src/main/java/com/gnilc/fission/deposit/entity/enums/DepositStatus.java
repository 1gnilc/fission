package com.gnilc.fission.deposit.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Deposit 生命周期状态。 */
public enum DepositStatus {
    PENDING("PENDING"),
    PAID("PAID"),
    CANCELLED("CANCELLED");

    @EnumValue
    @JsonValue
    private final String value;

    DepositStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static DepositStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (DepositStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Deposit status");
    }
}
