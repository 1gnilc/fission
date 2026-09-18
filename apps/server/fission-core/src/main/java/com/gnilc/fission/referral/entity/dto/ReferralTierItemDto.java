package com.gnilc.fission.referral.entity.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 一个固定推荐奖励档位的阈值与奖励率更新项。 */
@Data
public class ReferralTierItemDto {
    /** 固定推荐奖励档位，取 GOLD、PLATINUM 或 DIAMOND。 */
    private String tier;
    /** 晋级要求的有效直接推荐人数，必须为正整数且随档位严格递增。 */
    private Integer threshold;
    /** 按充值平台入账金额计算的奖励百分比，最多两位小数、严格大于零且小于 100，并随档位严格递增。 */
    private BigDecimal rate;
}
