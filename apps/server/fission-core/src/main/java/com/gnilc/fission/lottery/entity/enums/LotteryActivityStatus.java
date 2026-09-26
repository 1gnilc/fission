package com.gnilc.fission.lottery.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum LotteryActivityStatus {
    ENABLED("ENABLED"), DISABLED("DISABLED");

    @EnumValue
    @JsonValue
    private final String value;

    LotteryActivityStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static LotteryActivityStatus fromValue(String value) {
        for (LotteryActivityStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Lottery Activity Status");
    }
}
