package com.gnilc.fission.finance.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 余额变动方向的稳定持久化及 JSON 值。 */
public enum LedgerDirection {
    /** 增加客户可用余额。 */
    INCOME("INCOME"),
    /** 减少客户可用余额。 */
    EXPENSE("EXPENSE");

    /** 数据库和 JSON 使用的稳定方向值。 */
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
