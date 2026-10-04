package com.gnilc.fission.payment.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum PaymentProvider {
    NEKPAY("nekpay"),
    WATCHPAY("watchpay"),
    SUPPAY("suppay"),
    SHPAY("shpay"),
    KAKAPAY("kakapay"),
    XINGQIUPAY("xingqiupay"),
    DXPAY("dxpay"),
    ALLPAY("allpay");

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
