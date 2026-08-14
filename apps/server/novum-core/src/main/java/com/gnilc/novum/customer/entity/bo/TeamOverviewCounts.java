package com.gnilc.novum.customer.entity.bo;

import lombok.Data;

/** Team Overview 聚合查询结果。 */
@Data
public class TeamOverviewCounts {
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
}
