package com.gnilc.fission.referral.entity.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 一个固定 managed Referral Reward Tier 更新项。 */
@Data
public class ReferralTierItemDto {
    private String tier;
    private Integer threshold;
    private BigDecimal rate;
}
