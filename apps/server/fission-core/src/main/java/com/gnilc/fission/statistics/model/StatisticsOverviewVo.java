package com.gnilc.fission.statistics.model;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** 以当前真实客户分类重新计算的经营概览；邀请注册人数以邀请人的真实分类为准。 停用客户保留历史贡献，当前在线人数另要求账户启用。 */
@Data
public class StatisticsOverviewVo {
    /** 查询今日闭区间内注册且当前归类真实、未删除的客户人数。 */
    private Long todayNewCustomerCount;
    /** 当前未删除且归类真实的客户总人数。 */
    private Long totalCustomerCount;
    /** 今日闭区间内由当前真实且未删除邀请人直接邀请注册的人数；受邀客户本身不要求归类真实。 */
    private Long todayInvitedRegistrationCustomerCount;
    /** 由当前真实且未删除邀请人直接邀请注册的累计客户人数；受邀客户本身不要求归类真实。 */
    private Long totalInvitedRegistrationCustomerCount;
    /** 首次已支付充值发生在今日闭区间的受邀客户人数，受邀客户和邀请人均须当前真实且未删除。 */
    private Long todayInvitedEverDepositedCustomerCount;
    /** 累计至少有一笔已支付充值的受邀客户人数，受邀客户和邀请人均须当前真实且未删除。 */
    private Long totalInvitedEverDepositedCustomerCount;
    /** 今日闭区间内存在成功充值支付事实的当前真实客户去重人数。 */
    private Long todayDepositCustomerCount;
    /** 全历史存在成功充值支付事实的当前真实客户去重人数。 */
    private Long totalDepositCustomerCount;
    /** 全历史首笔成功充值支付事实发生在今日闭区间的当前真实客户人数。 */
    private Long todayFirstDepositCustomerCount;
    /** 今日闭区间内当前真实客户的成功充值平台入账金额合计，单位为 NGN、两位小数，不含赠金和推荐奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal todayDepositAmount;
    /** 全历史当前真实客户的成功充值平台入账金额合计，单位为 NGN、两位小数，不含赠金和推荐奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal totalDepositAmount;
    /** 今日闭区间内完成支付的提现申请金额合计，单位为 NGN，含手续费，按当前真实客户分类筛选。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal todayWithdrawalAmount;
    /** 全历史已支付提现的申请金额合计，单位为 NGN，含手续费，按当前真实客户分类筛选。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal totalWithdrawalAmount;
    /** 查询时刻仍在线且当前真实、未删除、启用的客户人数，在线有效期为最近十五分钟。 */
    private Long currentOnlineCustomerCount;
    /** UTC 活跃小时与今日闭区间相交的当前真实客户去重人数，不要求当前在线。 */
    private Long todayActiveCustomerCount;
    /** 今日闭区间内生成的工作收益流水合计，单位为 NGN、两位小数，按流水创建时间及当前真实客户分类筛选。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal todayWorkEarningAmount;
    /** 全历史工作收益流水合计，单位为 NGN、两位小数，仅统计当前真实客户，不含本金转入和收益转出。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal totalWorkEarningAmount;
}
