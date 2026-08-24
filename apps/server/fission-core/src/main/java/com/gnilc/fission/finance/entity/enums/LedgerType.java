package com.gnilc.fission.finance.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Customer Balance Ledger 的规范类型。 */
public enum LedgerType {
    COMPANY_REWARD("COMPANY_REWARD"),
    DEPOSIT("DEPOSIT"),
    DEPOSIT_GIFT("DEPOSIT_GIFT"),
    WITHDRAWAL_HOLD("WITHDRAWAL_HOLD"),
    WITHDRAWAL_RELEASE("WITHDRAWAL_RELEASE"),
    PENALTY("PENALTY"),
    REGISTRATION_GIFT("REGISTRATION_GIFT"),
    WORK_EARNING("WORK_EARNING"),
    REFERRAL_LEVEL_REWARD("REFERRAL_LEVEL_REWARD"),
    REFERRAL_TIER_REWARD("REFERRAL_TIER_REWARD"),
    PRODUCT_PURCHASE("PRODUCT_PURCHASE"),
    PRODUCT_EARNING_TRANSFER("PRODUCT_EARNING_TRANSFER");

    @EnumValue
    @JsonValue
    private final String value;

    LedgerType(String value) {
        this.value = value;
    }

    @JsonCreator
    public static LedgerType fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (LedgerType type : values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported Customer Balance Ledger type");
    }
}
