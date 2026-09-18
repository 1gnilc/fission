package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 一个支付子交易承载的已确认业务结果。 */
public enum PaymentSubTransactionOutcome {
    /** 付款已被确认成功。 */
    SUCCEEDED("SUCCEEDED"),
    /** 代付已被确认失败。 */
    FAILED("FAILED");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentSubTransactionOutcome(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentSubTransactionOutcome fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentSubTransactionOutcome outcome : values()) {
            if (outcome.value.equals(value)) {
                return outcome;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Sub-Transaction outcome");
    }
}
