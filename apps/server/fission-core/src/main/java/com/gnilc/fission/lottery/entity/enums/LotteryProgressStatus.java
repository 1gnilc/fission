package com.gnilc.fission.lottery.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum LotteryProgressStatus {
    NOT_STARTED("NOT_STARTED"), IN_PROGRESS("IN_PROGRESS"), SETTLED("SETTLED");

    @EnumValue
    @JsonValue
    private final String value;

    LotteryProgressStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static LotteryProgressStatus fromValue(String value) {
        for (LotteryProgressStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Lottery Progress Status");
    }
}
