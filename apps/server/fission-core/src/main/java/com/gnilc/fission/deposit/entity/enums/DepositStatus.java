package com.gnilc.fission.deposit.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 充值业务状态；显式字符串用于持久化和 JSON，不与支付交易状态混用。 */
public enum DepositStatus {
    /** 尚未应用首次成功代收结果。 */
    PENDING("PENDING"),
    /** 已应用首次成功代收结果；累计入账可能仍未达到目标本金。 */
    PAID("PAID"),
    /** 发起流程已关闭的充值。 */
    CANCELLED("CANCELLED");

    /** 数据库和 JSON 使用的稳定状态值。 */
    @EnumValue
    @JsonValue
    private final String value;

    DepositStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static DepositStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (DepositStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Deposit status");
    }
}
