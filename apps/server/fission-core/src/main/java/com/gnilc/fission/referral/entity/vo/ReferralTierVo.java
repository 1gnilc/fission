package com.gnilc.fission.referral.entity.vo;

import lombok.Data;

/** Referral Reward Tier 固定规则输出。 */
@Data
public class ReferralTierVo {
    private String tier;
    private Long threshold;
    private String rate;
}
