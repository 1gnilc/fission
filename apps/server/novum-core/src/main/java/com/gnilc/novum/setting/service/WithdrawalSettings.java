package com.gnilc.novum.setting.service;

import java.math.BigDecimal;
import java.time.LocalTime;

/** 一次 Withdrawal 配置读取的固定值快照。 */
public record WithdrawalSettings(
        BigDecimal feeRate,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        LocalTime processingStart,
        LocalTime processingEnd) {
}
