package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** 支付结果首次被确认的来源。 */
@Getter
public enum PaymentCompletionSource {
    /** 经 Provider 协议校验后确认结果。 */
    PROVIDER("PROVIDER"),
    /** 由管理员人工确认结果。 */
    ADMIN("ADMIN");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentCompletionSource(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentCompletionSource fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentCompletionSource source : values()) {
            if (source.value.equals(value)) {
                return source;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Completion Source");
    }
}
