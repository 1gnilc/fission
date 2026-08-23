package com.gnilc.fission.setting.service;

import lombok.Value;

import java.math.BigDecimal;
import java.util.List;

/** 一次 Deposit Completion 使用的 L1-L3 rate 快照。 */
@Value
public class ReferralLevelRates {
    BigDecimal level1;
    BigDecimal level2;
    BigDecimal level3;

    public List<BigDecimal> asList() {
        return List.of(level1, level2, level3);
    }
}
