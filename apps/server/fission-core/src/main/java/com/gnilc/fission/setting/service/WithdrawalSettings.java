package com.gnilc.fission.setting.service;

import lombok.Value;

import java.math.BigDecimal;

/** 一次 Withdrawal 配置读取的固定值快照。 */
@Value
public class WithdrawalSettings {
    BigDecimal feeRate;
    BigDecimal minAmount;
    BigDecimal maxAmount;
    WithdrawalSubmissionWindow submissionWindow;
    int dailyLimit;
}
