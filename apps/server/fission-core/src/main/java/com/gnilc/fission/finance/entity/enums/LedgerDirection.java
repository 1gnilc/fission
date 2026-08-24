package com.gnilc.fission.finance.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Customer Balance Ledger 余额变动方向。
 */
public enum LedgerDirection {
    INCOME("INCOME"),
    EXPENSE("EXPENSE");

    @EnumValue
    @JsonValue
    private final String value;

    LedgerDirection(String value) {
        this.value = value;
    }

    @JsonCreator
    public static LedgerDirection fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (LedgerDirection direction : values()) {
            if (direction.value.equals(value)) {
                return direction;
            }
        }
        throw new IllegalArgumentException("Unsupported Customer Balance Ledger direction");
    }
}
