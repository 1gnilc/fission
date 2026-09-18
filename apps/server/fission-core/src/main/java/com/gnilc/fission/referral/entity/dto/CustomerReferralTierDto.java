package com.gnilc.fission.referral.entity.dto;

import lombok.Data;

/** 管理员手工设置客户推荐奖励档位的输入，同时关闭自动晋级。 */
@Data
public class CustomerReferralTierDto {
    /** 目标推荐奖励档位，取 REGULAR、GOLD、PLATINUM 或 DIAMOND；成功后关闭自动晋级。 */
    private String tier;
}
