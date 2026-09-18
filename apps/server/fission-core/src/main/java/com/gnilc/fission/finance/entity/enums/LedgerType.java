package com.gnilc.fission.finance.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 客户余额流水业务类型及其固定收支方向。 */
public enum LedgerType {
    /** 公司奖励入账。 */
    COMPANY_REWARD("COMPANY_REWARD", LedgerDirection.INCOME),
    /** 成功代收的平台入账金额，不含赠金。 */
    DEPOSIT("DEPOSIT", LedgerDirection.INCOME),
    /** 达到充值本金门槛后的赠金入账。 */
    DEPOSIT_GIFT("DEPOSIT_GIFT", LedgerDirection.INCOME),
    /** 提交提现时扣减可用余额，金额为申请全额。 */
    WITHDRAWAL_HOLD("WITHDRAWAL_HOLD", LedgerDirection.EXPENSE),
    /** 拒绝或最终终止提现时一次性返还占用余额。 */
    WITHDRAWAL_RELEASE("WITHDRAWAL_RELEASE", LedgerDirection.INCOME),
    /** 罚款扣减余额。 */
    PENALTY("PENALTY", LedgerDirection.EXPENSE),
    /** 客户成功注册的一次性赠金。 */
    REGISTRATION_GIFT("REGISTRATION_GIFT", LedgerDirection.INCOME),
    /** 工作收益入账类型。 */
    WORK_EARNING("WORK_EARNING", LedgerDirection.INCOME),
    /** 按推荐层级计算的奖励入账。 */
    REFERRAL_LEVEL_REWARD("REFERRAL_LEVEL_REWARD", LedgerDirection.INCOME),
    /** 按直接推荐人当前等级计算的奖励入账。 */
    REFERRAL_TIER_REWARD("REFERRAL_TIER_REWARD", LedgerDirection.INCOME),
    /** 购买收益产品时扣减客户余额。 */
    PRODUCT_PURCHASE("PRODUCT_PURCHASE", LedgerDirection.EXPENSE),
    /** 产品收益从订单收益余额转入客户可用余额。 */
    PRODUCT_EARNING_TRANSFER("PRODUCT_EARNING_TRANSFER", LedgerDirection.INCOME);

    /** 数据库和 JSON 使用的稳定业务类型值。 */
    @EnumValue
    @JsonValue
    private final String value;
    /** 该业务类型唯一对应的余额收支方向。 */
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
