package com.gnilc.fission.lottery.entity.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum LotteryEntryResult {
    PENDING("PENDING"), WON("WON"), NOT_WON("NOT_WON");

    @JsonValue
    private final String value;

    LotteryEntryResult(String value) { this.value = value; }

    @JsonCreator
    public static LotteryEntryResult fromValue(String value) {
        for (LotteryEntryResult result : values()) {
            if (result.value.equals(value)) { return result; }
        }
        throw new IllegalArgumentException("Unsupported Lottery Entry Result");
    }
}
