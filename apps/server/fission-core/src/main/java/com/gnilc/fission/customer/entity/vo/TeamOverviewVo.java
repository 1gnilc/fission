package com.gnilc.fission.customer.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** 当前客户团队人数、推荐收益及档位进度，不按真实客户统计分类筛除团队关系。 */
@Data
public class TeamOverviewVo {
    /** L1 直接邀请注册人数，不按真实客户统计分类筛除。 */
    private Long directRegistrationCount;

    /** L1 团队关系中已取得首次充值资格的人数，不受真实客户统计分类影响。 */
    private Long qualifiedDirectReferralCount;

    /** L1 至 L3 团队关系总人数，同一所属客户与团队成员仅一条关系。 */
    private Long totalTeamSize;

    /** L1 推荐层级团队人数。 */
    private Long level1Count;

    /** L2 推荐层级团队人数。 */
    private Long level2Count;

    /** L3 推荐层级团队人数。 */
    private Long level3Count;

    /** L1 至 L3 团队中至少有一笔已支付充值的客户人数。 */
    private Long everDepositedCustomerCount;

    /** 设备所报 UTC 偏移对应本地今日内注册的 L1 至 L3 团队人数，范围包含今日零点且不含明日零点。 */
    private Long todayTeamSize;

    /** 设备本地今日首次产生已支付充值的 L1 至 L3 团队客户人数。 */
    private Long todayNewEverDepositedCustomerCount;

    /** L1 推荐层级的当前奖励百分比，最多两位小数，不是小数比例。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level1CommissionRate;

    /** L2 推荐层级的当前奖励百分比，最多两位小数，不是小数比例。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level2CommissionRate;

    /** L3 推荐层级的当前奖励百分比，最多两位小数，不是小数比例。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level3CommissionRate;

    /** L1 推荐层级奖励的累计已入账收益，单位为 NGN、两位小数，不含推荐档位奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level1TotalEarned;

    /** L2 推荐层级奖励的累计已入账收益，单位为 NGN、两位小数，不含推荐档位奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level2TotalEarned;

    /** L3 推荐层级奖励的累计已入账收益，单位为 NGN、两位小数，不含推荐档位奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level3TotalEarned;

    /** 不可变的六位数字邀请码，保留前导零，000000 不可用。 */
    private String invitationCode;

    /** 当前推荐奖励档位：REGULAR、GOLD、PLATINUM 或 DIAMOND，与 L1 至 L3 推荐层级不同。 */
    private String referralTier;

    /** 是否启用推荐档位自动晋级；手工设档后关闭，重新开启时按当前有效直推人数补足档位且不降级。 */
    private Boolean autoTier;

    /** 当前推荐档位奖励百分比，最多两位小数；普通档位为零。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal currentTierRate;

    /** 下一推荐奖励档位编码；已处最高档位时为 null。 */
    private String nextTier;

    /** 下一推荐奖励档位要求的有效直接推荐人数；已处最高档位时为 null。 */
    private Integer nextTierThreshold;

    /** 距离下一推荐档位仍需的有效直接推荐人数，最低为零；最高档位时为 null。 */
    private Long nextTierRemaining;

    /** 当前是否已为最高推荐奖励档位。 */
    private Boolean highestTier;
}
