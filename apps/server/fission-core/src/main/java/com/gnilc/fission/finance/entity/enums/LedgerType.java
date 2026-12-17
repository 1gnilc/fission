package com.gnilc.fission.finance.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Customer Balance Ledger 的规范类型。 */
public enum LedgerType {
    COMPANY_REWARD("COMPANY_REWARD", LedgerDirection.INCOME),
    CASH_BONUS("CASH_BONUS", LedgerDirection.INCOME),
    LOTTERY_REWARD("LOTTERY_REWARD", LedgerDirection.INCOME),
    DEPOSIT("DEPOSIT", LedgerDirection.INCOME),
    DEPOSIT_GIFT("DEPOSIT_GIFT", LedgerDirection.INCOME),
    WITHDRAWAL_HOLD("WITHDRAWAL_HOLD", LedgerDirection.EXPENSE),
    WITHDRAWAL_RELEASE("WITHDRAWAL_RELEASE", LedgerDirection.INCOME),
    PENALTY("PENALTY", LedgerDirection.EXPENSE),
    REGISTRATION_GIFT("REGISTRATION_GIFT", LedgerDirection.INCOME),
    WORK_EARNING("WORK_EARNING", LedgerDirection.INCOME),
    REFERRAL_LEVEL_REWARD("REFERRAL_LEVEL_REWARD", LedgerDirection.INCOME),
    REFERRAL_TIER_REWARD("REFERRAL_TIER_REWARD", LedgerDirection.INCOME),
    COMPUTE_WALLET_IN("COMPUTE_WALLET_IN", LedgerDirection.EXPENSE),
    COMPUTE_WALLET_OUT("COMPUTE_WALLET_OUT", LedgerDirection.INCOME),
    PRODUCT_PURCHASE("PRODUCT_PURCHASE", LedgerDirection.EXPENSE),
    PRODUCT_EARNING_TRANSFER("PRODUCT_EARNING_TRANSFER", LedgerDirection.INCOME);

    @EnumValue
    @JsonValue
    private final String value;
    private final LedgerDirection direction;

    LedgerType(String value, LedgerDirection direction) {
        this.value = value;
        this.direction = direction;
    }

    /** 返回该 Customer Balance Movement 类型唯一允许的方向。 */
    public LedgerDirection direction() {
        return direction;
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
