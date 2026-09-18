package com.gnilc.fission.market.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/** 产品流水类型，数据库数值与 JSON 字符串使用显式固定映射。 */
@Getter
public enum ProductLedgerType {
    /** 领取工作收益；数据库值 1，JSON 值 EARNING。 */
    EARNING(1, "EARNING"),
    /** 购买时本金转入产品订单；数据库值 2，JSON 值 TRANSFER_IN。 */
    TRANSFER_IN(2, "TRANSFER_IN"),
    /** 订单收益转入客户可用余额；数据库值 3，JSON 值 TRANSFER_OUT。 */
    TRANSFER_OUT(3, "TRANSFER_OUT");

    /** 数据库持久化的固定整数编码。 */
    @EnumValue
    private final int value;
    /** 对外 JSON 使用的固定字符串编码。 */
    @JsonValue
    private final String jsonValue;

    ProductLedgerType(int value, String jsonValue) {
        this.value = value;
        this.jsonValue = jsonValue;
    }

    @JsonCreator
    public static ProductLedgerType fromJsonValue(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(type -> type.jsonValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported Product ledger type: " + value));
    }
}
