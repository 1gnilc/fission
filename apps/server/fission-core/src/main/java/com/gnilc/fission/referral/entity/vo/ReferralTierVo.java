package com.gnilc.fission.referral.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** Referral Reward Tier 固定规则输出。 */
@Data
public class ReferralTierVo {
    private String tier;
    private Integer threshold;

    @FormatBigDecimal(writeAsString = false)
    private BigDecimal rate;
}
