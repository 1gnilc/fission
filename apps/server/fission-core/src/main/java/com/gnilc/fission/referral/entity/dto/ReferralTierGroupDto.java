package com.gnilc.fission.referral.entity.dto;

import lombok.Data;

import java.util.List;

/** 三个 managed Referral Reward Tier 的原子更新组。 */
@Data
public class ReferralTierGroupDto {
    private List<ReferralTierItemDto> tiers;
}
