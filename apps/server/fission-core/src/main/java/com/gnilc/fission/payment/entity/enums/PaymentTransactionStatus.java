package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** 单次支付交易的生命周期状态，区别于所属业务请求状态。 */
@Getter
public enum PaymentTransactionStatus {
    /** 执行仍在进行或尚未得到最终结果。 */
    IN_PROGRESS("IN_PROGRESS"),
    /** 已确认支付成功。 */
    COMPLETED("COMPLETED"),
    /** 本次支付执行已失败；所属提现仍可能允许下一次尝试。 */
    FAILED("FAILED"),
    /** 代收发起已关闭，不继续使用该交易发起付款。 */
    CLOSED("CLOSED");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentTransactionStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentTransactionStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentTransactionStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Transaction Status");
    }
}
