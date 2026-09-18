package com.gnilc.fission.setting.service;

import lombok.Value;

import java.math.BigDecimal;

/** 一次读取获得的提现业务配置快照。 */
@Value
public class WithdrawalSettings {
    /** 提现手续费百分比，范围 0（含）至 100（不含），最多两位小数。 */
    BigDecimal feeRate;
    /** 允许申请提现的最小金额，单位为 NGN，必须为正整数。 */
    BigDecimal minAmount;
    /** 允许申请提现的最大金额，单位为 NGN，必须为不小于最小金额的正整数。 */
    BigDecimal maxAmount;
    /** 与本次费率和额度一起读取的提现申请时间限制快照。 */
    WithdrawalSubmissionWindow submissionWindow;
}
