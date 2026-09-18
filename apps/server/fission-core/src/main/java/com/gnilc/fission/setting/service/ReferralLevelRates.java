package com.gnilc.fission.setting.service;

import lombok.Value;

import java.math.BigDecimal;
import java.util.List;

/** 一次读取获得的 L1 至 L3 推荐奖励率快照。 */
@Value
public class ReferralLevelRates {
    /** L1 推荐层级奖励百分比快照，范围 0（含）至 100（不含），最多两位小数。 */
    BigDecimal level1;
    /** L2 推荐层级奖励百分比快照，范围 0（含）至 100（不含），最多两位小数。 */
    BigDecimal level2;
    /** L3 推荐层级奖励百分比快照，范围 0（含）至 100（不含），最多两位小数。 */
    BigDecimal level3;

    public List<BigDecimal> asList() {
        return List.of(level1, level2, level3);
    }
}
