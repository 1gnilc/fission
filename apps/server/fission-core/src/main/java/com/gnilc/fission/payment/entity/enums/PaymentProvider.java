package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/** 支付协议实现的稳定 Provider 标识。 */
@Getter
public enum PaymentProvider {
    /** NekPay 支付协议。 */
    NEKPAY("nekpay"),
    /** WatchPay 支付协议。 */
    WATCHPAY("watchpay"),
    /** Suppay 支付协议。 */
    SUPPAY("suppay"),
    /** SHPay 支付协议。 */
    SHPAY("shpay");

    /** 数据库和 JSON 使用的稳定协议值。 */
    @EnumValue
    @JsonValue
    private final String value;

    PaymentProvider(String value) {
        this.value = value;
    }

    @JsonCreator
    public static PaymentProvider fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (PaymentProvider provider : values()) {
            if (provider.value.equals(value)) {
                return provider;
            }
        }
        throw new IllegalArgumentException("Unsupported Payment Provider");
    }
}
