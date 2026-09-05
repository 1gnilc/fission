package com.gnilc.fission.customer.entity.bo;

import lombok.Data;

import java.math.BigDecimal;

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

    /** L1-L3 Ever-Deposited Customer 数量。 */
    private Long everDepositedCustomerCount;

    /** UTC 当日注册的 L1-L3 Customer 数量。 */
    private Long todayTeamSize;

    /** 本地今日首次成为 Ever-Deposited Customer 的 L1-L3 Customer 数量。 */
    private Long todayNewEverDepositedCustomerCount;

    /** L1 Referral Level Reward 累计收益。 */
    private BigDecimal level1TotalEarned;

    /** L2 Referral Level Reward 累计收益。 */
    private BigDecimal level2TotalEarned;

    /** L3 Referral Level Reward 累计收益。 */
    private BigDecimal level3TotalEarned;
}
