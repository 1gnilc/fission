package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** Provider 执行的支付操作，区别于所属业务记录类型。 */
@Getter
public enum PaymentOperation {
    /** 为充值收取资金的代收操作。 */
    COLLECTION("COLLECTION"),
    /** 向提现收款账户支付净额的代付操作。 */
    TRANSFER("TRANSFER");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentOperation(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentOperation fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentOperation operation : values()) {
            if (operation.value.equals(value)) {
                return operation;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Operation");
    }
}
