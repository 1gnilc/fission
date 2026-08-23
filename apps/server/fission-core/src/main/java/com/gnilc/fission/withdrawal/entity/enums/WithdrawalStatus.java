package com.gnilc.fission.withdrawal.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Withdrawal 单向生命周期状态。 */
public enum WithdrawalStatus {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    TRANSFER_INITIATING("TRANSFER_INITIATING"),
    TRANSFERRING("TRANSFERRING"),
    TRANSFER_RETRY_PENDING("TRANSFER_RETRY_PENDING"),
    REJECTED("REJECTED"),
    PAID("PAID"),
    TRANSFER_FAILED("TRANSFER_FAILED");

    @EnumValue
    @JsonValue
    private final String value;

    WithdrawalStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static WithdrawalStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (WithdrawalStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Withdrawal status");
    }
}
