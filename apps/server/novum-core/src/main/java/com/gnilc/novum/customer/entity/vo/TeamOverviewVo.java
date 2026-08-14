package com.gnilc.novum.customer.entity.vo;

import lombok.Data;

/** 当前 Customer 的 Team Overview。 */
@Data
public class TeamOverviewVo {
    /** L1 直接注册人数。 */
    private Long directRegistrationCount;

    /** Qualified Direct Referral 人数。 */
    private Long qualifiedDirectReferralCount;

    /** L1-L3 去重团队总人数。 */
    private Long totalTeamSize;

    /** L1 团队人数。 */
    private Long level1Count;

    /** L2 团队人数。 */
    private Long level2Count;

    /** L3 团队人数。 */
    private Long level3Count;

    /** 当前 Customer 的不可变邀请码。 */
    private String invitationCode;

    /** 当前 Customer 的 Referral Tier。 */
    private String referralTier;

    /** 是否自动进行 Referral Tier Progression。 */
    private Boolean autoTier;
}
