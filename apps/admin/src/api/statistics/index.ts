import { requestClient } from '#/api/request';

export namespace StatisticsApi {
  /** 运营统计分桶粒度：HOUR 按自然小时，DAY 按配置时区自然日。 */
  export const Granularities = ['HOUR', 'DAY'] as const;

  /** 趋势分桶粒度：HOUR 为自然小时，DAY 为自然日，均按查询时区对齐。 */
  export type Granularity = (typeof Granularities)[number];
  /** 统计金额的 NGN 十进制字符串，避免浮点计算损失精度。 */
  export type Amount = `${number}`;

  /** 统计首页今天区间的 UTC 起止瞬间，由前端从显示时区转换。 */
  export interface OverviewQuery {
    /** 统计区间起点，ISO 8601 UTC 时间，包含该瞬间。 */
    from: string;
    /** 统计区间终点，ISO 8601 UTC 时间，包含该瞬间。 */
    to: string;
  }

  /** 运营统计概览；所有指标按当前客户真实分类回溯过滤，邀请指标按自身独立口径处理。 */
  export interface Overview {
    /** 当前启用的真实客户中，最近十五分钟内有活动的去重人数。以十进制整数字符串传输。 */
    currentOnlineCustomerCount: string;
    /** 今天区间内存在相交 UTC 活动小时的当前真实客户去重人数。以十进制整数字符串传输。 */
    todayActiveCustomerCount: string;
    /** 今天成功收款的累计入账金额，不含赠金，包含 INITIAL、REPEAT 和人工完成。单位为 NGN 十进制字符串，输出至少两位小数。 */
    todayDepositAmount: Amount;
    /** 今天存在成功收款的当前真实客户去重人数。以十进制整数字符串传输。 */
    todayDepositCustomerCount: string;
    /** 最早成功收款发生在今天的当前真实客户人数。以十进制整数字符串传输。 */
    todayFirstDepositCustomerCount: string;
    /** 今天首次出现已支付充值，且自身及直接邀请人当前都为真实客户的被邀请客户人数。以十进制整数字符串传输。 */
    todayInvitedEverDepositedCustomerCount: string;
    /** 今天注册且直接邀请人当前为真实客户的被邀请客户人数，不按被邀请者真实分类过滤。以十进制整数字符串传输。 */
    todayInvitedRegistrationCustomerCount: string;
    /** 今天注册的当前真实客户人数。以十进制整数字符串传输。 */
    todayNewCustomerCount: string;
    /** 今天支付完成的当前真实客户提现申请金额总和，包含手续费。单位为 NGN 十进制字符串，输出至少两位小数。 */
    todayWithdrawalAmount: Amount;
    /** 今天创建的当前真实客户产品 EARNING 流水金额总和。单位为 NGN 十进制字符串，输出至少两位小数。 */
    todayWorkEarningAmount: Amount;
    /** 当前真实客户总人数。以十进制整数字符串传输。 */
    totalCustomerCount: string;
    /** 当前真实客户全部成功收款入账金额，不含赠金，包含重复支付和人工完成。单位为 NGN 十进制字符串，输出至少两位小数。 */
    totalDepositAmount: Amount;
    /** 曾有成功收款的当前真实客户去重人数。以十进制整数字符串传输。 */
    totalDepositCustomerCount: string;
    /** 曾有已支付充值，且自身及直接邀请人当前都为真实客户的被邀请客户总人数。以十进制整数字符串传输。 */
    totalInvitedEverDepositedCustomerCount: string;
    /** 直接邀请人当前为真实客户的被邀请注册客户总人数，不按被邀请者真实分类过滤。以十进制整数字符串传输。 */
    totalInvitedRegistrationCustomerCount: string;
    /** 当前真实客户全部已支付提现的申请金额总和，包含手续费。单位为 NGN 十进制字符串，输出至少两位小数。 */
    totalWithdrawalAmount: Amount;
    /** 当前真实客户全部产品 EARNING 流水金额总和。单位为 NGN 十进制字符串，输出至少两位小数。 */
    totalWorkEarningAmount: Amount;
  }

  /** 区间统计输入；在继承的闭区间上按显示时区划分自然小时或自然日。 */
  export interface RangeQuery extends OverviewQuery {
    /** 趋势时间桶粒度；小时最多七个经过日，天最多九十个本地自然日。 */
    granularity: Granularity;
    /** 趋势时间桶对齐使用的 IANA 显示时区 ID。 */
    timezone: string;
  }

  /** 整个查询区间的统计汇总；人数独立去重，不能由时间桶人数相加得到。 */
  export interface RangeSummary {
    /** 有活动小时与区间相交的当前真实客户去重人数，十进制整数字符串。 */
    activeCustomerCount: string;
    /** 成功收款累计入账金额，NGN 十进制字符串，输出至少两位小数，含重复支付和人工完成，不含赠金。 */
    depositAmount: Amount;
    /** 区间内存在成功收款的当前真实客户去重人数，十进制整数字符串。 */
    depositCustomerCount: string;
    /** 首次成功收款发生在区间内的当前真实客户人数，十进制整数字符串。 */
    firstDepositCustomerCount: string;
    /** 区间内注册的当前真实客户人数，十进制整数字符串。 */
    newCustomerCount: string;
    /** 区间内支付完成的提现申请金额总和，NGN 十进制字符串，输出至少两位小数，包含手续费。 */
    withdrawalAmount: Amount;
  }

  /** 单个时间桶的统计值；字段口径沿用区间汇总，在该桶内独立去重。 */
  export interface TrendPoint extends RangeSummary {
    /** 按查询时区对齐的自然小时或自然日起点，ISO 8601 UTC 时间；首尾桶统计范围会被查询区间截取，但该标签仍保留自然起点。 */
    bucketStart: string;
  }

  /** 区间统计结果，同时返回独立去重汇总和补零后的时间桶。 */
  export interface Range {
    /** 按时间排序的趋势点；缺失的时间桶填零。 */
    points: TrendPoint[];
    /** 完整查询区间独立计算的汇总，不是各桶人数之和。 */
    summary: RangeSummary;
  }
}

export function getStatisticsOverview(data: StatisticsApi.OverviewQuery) {
  return requestClient.post<StatisticsApi.Overview>(
    '/statistics/overview',
    data,
  );
}

export function getStatisticsRange(data: StatisticsApi.RangeQuery) {
  return requestClient.post<StatisticsApi.Range>('/statistics/range', data);
}
