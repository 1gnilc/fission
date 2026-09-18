package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 同一代收交易下的付款分类，控制首次完成和后续追加行为。 */
public enum PaymentSubTransactionType {
    /** 用于首次完成的付款身份，完成父交易并把充值标为已支付。 */
    INITIAL("INITIAL"),
    /** 追加付款身份，只追加入账，不改写父交易首次完成状态；允许先于 INITIAL 投递。 */
    REPEAT("REPEAT");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentSubTransactionType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentSubTransactionType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentSubTransactionType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Sub-Transaction type");
    }
}
