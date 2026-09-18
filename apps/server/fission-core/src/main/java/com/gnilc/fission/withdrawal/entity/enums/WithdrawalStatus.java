package com.gnilc.fission.withdrawal.entity.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 提现请求的业务状态；一次提现可顺序经历多次代付尝试，仅最终状态结束资金占用。 */
public enum WithdrawalStatus {
    /** 已提交并占用申请全额，等待管理员审核。 */
    PENDING("PENDING"),
    /** 审核通过，等待创建代付尝试。 */
    APPROVED("APPROVED"),
    /** 已有活动代付尝试，正在发起或发起结果尚不确定。 */
    TRANSFER_INITIATING("TRANSFER_INITIATING"),
    /** 当前代付尝试已被可信受理，等待最终结果。 */
    TRANSFERRING("TRANSFERRING"),
    /** 上次代付尝试已失败，仍保留资金占用，可创建新尝试或最终终止。 */
    TRANSFER_RETRY_PENDING("TRANSFER_RETRY_PENDING"),
    /** 管理员已拒绝请求并一次性释放占用资金。 */
    REJECTED("REJECTED"),
    /** 代付成功，申请金额计入客户累计已付提现金额。 */
    PAID("PAID"),
    /** 管理员最终终止提现并释放占用资金，不再创建新的代付尝试。 */
    TRANSFER_FAILED("TRANSFER_FAILED");

    /** 数据库和 JSON 使用的稳定业务状态值。 */
    @EnumValue
    @JsonValue
    private final String value;

    WithdrawalStatus(String value) {
        this.value = value;
    }

    @JsonCreator
    public static WithdrawalStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (WithdrawalStatus status : values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported Withdrawal status");
    }
}
