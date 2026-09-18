package com.gnilc.fission.market.entity.enums;

import com.fasterxml.jackson.annotation.JsonValue;

import lombok.Getter;

/** 根据当前时间与订单到期时间计算的展示状态。 */
@Getter
public enum ProductOrderStatus {
    /** 查询时刻早于订单到期时间。 */
    IN_PROGRESS("IN_PROGRESS"),
    /** 查询时刻已到达或超过订单到期时间。 */
    EXPIRED("EXPIRED");

    /** JSON 使用的固定订单状态编码。 */
    @JsonValue
    private final String value;

    ProductOrderStatus(String value) {
        this.value = value;
    }
}
