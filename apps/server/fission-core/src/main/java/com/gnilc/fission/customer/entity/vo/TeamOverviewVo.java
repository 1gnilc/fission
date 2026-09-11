package com.gnilc.fission.customer.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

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

    /** L1-L3 Ever-Deposited Customer 数量。 */
    private Long everDepositedCustomerCount;

    /** 当前 Customer 所在设备本地今日注册的 L1-L3 Customer 数量。 */
    private Long todayTeamSize;

    /** 本地今日首次成为 Ever-Deposited Customer 的 L1-L3 Customer 数量。 */
    private Long todayNewEverDepositedCustomerCount;

    /** L1 Referral Level Reward 当前佣金率。 */
    @FormatBigDecimal
    private BigDecimal level1CommissionRate;

    /** L2 Referral Level Reward 当前佣金率。 */
    @FormatBigDecimal
    private BigDecimal level2CommissionRate;

    /** L3 Referral Level Reward 当前佣金率。 */
    @FormatBigDecimal
    private BigDecimal level3CommissionRate;

    /** L1 Referral Level Reward 累计收益。 */
    @FormatBigDecimal
    private BigDecimal level1TotalEarned;

    /** L2 Referral Level Reward 累计收益。 */
    @FormatBigDecimal
    private BigDecimal level2TotalEarned;

    /** L3 Referral Level Reward 累计收益。 */
    @FormatBigDecimal
    private BigDecimal level3TotalEarned;

    /** 当前 Customer 的不可变邀请码。 */
    private String invitationCode;

    /** 当前 Customer 的 Referral Tier。 */
    private String referralTier;

    /** 是否自动进行 Referral Tier Progression。 */
    private Boolean autoTier;

    /** 当前 Referral Tier Reward 比例。 */
    @FormatBigDecimal
    private BigDecimal currentTierRate;

    /** 下一 Referral Tier；最高 Tier 时为空。 */
    private String nextTier;

    /** 下一 Referral Tier 的 Qualified Direct Referral 阈值。 */
    private Integer nextTierThreshold;

    /** 达到下一 Referral Tier 仍需的 Qualified Direct Referral 数量。 */
    private Long nextTierRemaining;

    /** 当前是否已是最高 Referral Tier。 */
    private Boolean highestTier;
}
