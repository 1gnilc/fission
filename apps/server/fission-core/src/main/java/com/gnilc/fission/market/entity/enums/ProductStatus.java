package com.gnilc.fission.market.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;

/** 收益产品是否接受新购买的固定协议状态。 */
@Getter
public enum ProductStatus {
    /** 允许新购买的启用产品。 */
    ENABLED("ENABLED"),
    /** 停止新购买的产品，既有订单保持原有生命周期。 */
    DISABLED("DISABLED");

    /** 数据库和 JSON 共用的固定产品状态编码。 */
    @EnumValue
    @JsonValue
    private final String value;

    ProductStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static ProductStatus fromValue(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(status -> status.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported Product status: " + value));
    }
}
