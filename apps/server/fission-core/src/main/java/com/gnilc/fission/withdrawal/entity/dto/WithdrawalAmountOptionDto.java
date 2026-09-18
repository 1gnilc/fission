package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 创建或完整更新提现金额选项的输入。 */
@Data
public class WithdrawalAmountOptionDto {
    /** 必填的正整数 NGN 金额字符串，最多十七位整数，允许无数值影响的尾随零；必须位于当前提现范围。 */
    private String amount;
}
