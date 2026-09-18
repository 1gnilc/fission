package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** 回调投递的处理分类，与 Provider 协议 ACK 及资金结果分开表达。 */
@Getter
public enum ProviderCallbackLogResult {
    /** 新的支付结果已成功应用。 */
    APPLIED("APPLIED"),
    /** 可信通知已记录，但尚不足以应用最终支付结果。 */
    RECORDED("RECORDED"),
    /** 已接受结果的重复投递，没有重复应用业务影响。 */
    DUPLICATE("DUPLICATE"),
    /** 报文、签名或绑定事实未通过校验。 */
    INVALID("INVALID"),
    /** 可信事实与已有权威支付结果冲突。 */
    CONFLICT("CONFLICT"),
    /** 本次处理或收尾发生系统失败。 */
    PROCESSING_FAILED("PROCESSING_FAILED");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    ProviderCallbackLogResult(String value) {
        this.value = value;
    }

    @JsonCreator
    public static ProviderCallbackLogResult fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (ProviderCallbackLogResult result : values()) {
            if (result.value.equals(value)) {
                return result;
            }
        }
        throw new IllegalArgumentException("Unsupported Provider Callback Log Result");
    }
}
