package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** 支付交易引用的业务记录类型。 */
@Getter
public enum PaymentTransactionType {
    /** refId 指向充值记录。 */
    DEPOSIT("DEPOSIT"),
    /** refId 指向提现记录，一笔提现可关联多次代付尝试。 */
    WITHDRAWAL("WITHDRAWAL");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentTransactionType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentTransactionType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentTransactionType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Transaction Type");
    }
}
