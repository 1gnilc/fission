package com.gnilc.fission.referral.entity.dto;

import lombok.Data;

import java.util.List;

/** 黄金、铂金、钻石三个推荐档位规则的原子更新输入。 */
@Data
public class ReferralTierGroupDto {
    /** 必填的三个规则，必须按 GOLD、PLATINUM、DIAMOND 顺序提交，阈值和奖励率均严格递增。 */
    private List<ReferralTierItemDto> tiers;
}
