import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace SettingApi {
  /** 工作或提现日历使用的星期协议值，按各自配置时区解释。 */
  export const Weekdays = [
    'MONDAY',
    'TUESDAY',
    'WEDNESDAY',
    'THURSDAY',
    'FRIDAY',
    'SATURDAY',
    'SUNDAY',
  ] as const;

  /** 星期标识，采用 Java DayOfWeek 同名常量。 */
  export type Weekday = (typeof Weekdays)[number];

  /** 充值收银台返回来源白名单设置。 */
  export interface PaymentSetting {
    /** 允许充值收银台返回的来源地址文本；读取未配置时可能为 null（现有前端类型未表达），写入必须提供非空合法来源。 */
    redirectOrigins: string;
  }

  /** 一级至三级推荐奖励百分比配置。 */
  export interface ReferralLevelSetting {
    /** 一级推荐奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    level1Rate: string;
    /** 二级推荐奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    level2Rate: string;
    /** 三级推荐奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    level3Rate: string;
  }

  /** 注册赠金和注册来源国家分类配置。 */
  export interface RegSetting {
    /** 正常国家的 ISO 两位代码集合；非空时仅注册与活动国家均为有效代码且均不在集合内才提示异常，空集合关闭提示。 */
    normalRegistrationCountryCodes: string[];
    /** 成功注册时一次性发放的赠金，NGN 十进制字符串，最多两位有效小数。 */
    regGiftAmount: string;
  }

  /** 管理员修改固定业务配置的审计记录。 */
  export interface SettingLog {
    /** 执行配置修改的管理员记录 ID（sys_admin.id），以十进制字符串传输；不同于支付对账保存的授权主体 ID。 */
    adminId: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 被修改的固定业务配置项名称。 */
    name: string;
    /** 修改后的配置文本；null 表示删除可选配置，空字符串仍可能表示空工作星期等有效值。 */
    newValue: null | string;
    /** 修改前保存的配置文本；原记录不存在时为 null，空字符串仍可能是有效配置。 */
    oldValue: null | string;
  }

  /** 客服服务时间及可选 Telegram 联系入口。 */
  export interface CustomerSupportSettings {
    /** 客服服务时间的展示文本。 */
    supportHours: string;
    /** Telegram 机器人地址；未配置时为 null。 */
    telegramBotLink: null | string;
    /** Telegram 频道地址；未配置时为 null。 */
    telegramChannelLink: null | string;
    /** Telegram 人工客服地址；未配置时为 null。 */
    telegramSupportLink: null | string;
  }

  /** 配置变更日志分页筛选条件。 */
  export interface SettingLogQuery extends PageParams {
    /** 按执行配置修改的管理员记录 ID（sys_admin.id）筛选；省略时不限定。 */
    adminId?: string;
    /** 创建时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    createTimeFrom?: string;
    /** 创建时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    createTimeTo?: string;
    /** 按固定业务配置项名称筛选；省略时不限定。 */
    name?: string;
  }

  /** 提现额度、费率与独立提交时段配置。 */
  export interface WithdrawalSetting {
    /** 提现手续费率，百分数的十进制字符串，例如 1.00 表示 1%。 */
    feeRate: string;
    /** 允许提交的最大提现金额，整 NGN 金额，以十进制字符串传输。 */
    maxAmount: string;
    /** 允许提交的最小提现金额，整 NGN 金额，以十进制字符串传输。 */
    minAmount: string;
    /** 允许提交提现的结束时间，提现窗口配置时区中的本地时刻。 */
    submissionEnd: string;
    /** 允许提交提现的开始时间，提现窗口配置时区中的本地时刻。 */
    submissionStart: string;
    /** 提现提交窗口使用的 IANA 时区 ID，与工作时区独立。 */
    submissionTimeZone: string;
    /** 允许提交提现的星期集合；按提现提交窗口配置的时区判断。 */
    submissionWeekdays: Weekday[];
    /** 是否限制提现提交的星期和时段。 */
    submissionWindowEnabled: boolean;
  }

  /** 提现设置写入输入；提交须提供有效 HH:mm 起止时间，关闭窗口仍校验时间，类型中的 null 仅表示表单尚未填写。 */
  export type WithdrawalSettingInput = {
    /** 提现窗口结束本地时间，提交必须为有效 HH:mm；null 表示尚未填写，关闭窗口也不能提交 null。 */
    submissionEnd: null | string;
    /** 提现窗口开始本地时间，提交必须为有效 HH:mm；null 表示尚未填写，关闭窗口也不能提交 null。 */
    submissionStart: null | string;
  } & Omit<
    WithdrawalSetting,
    'submissionEnd' | 'submissionStart'
  >;

  /** 完成工作的星期与时区配置，独立于提现提交窗口。 */
  export interface WorkSetting {
    /** 允许完成工作的星期集合；空集合表示暂停工作。 */
    allowedWeekdays: Weekday[];
    /** 工作日期使用的 IANA 时区 ID，默认 Africa/Lagos。 */
    timeZone: string;
  }

  /** 客户推荐等级编码。 */
  export type ReferralTier = 'DIAMOND' | 'GOLD' | 'PLATINUM' | 'REGULAR';

  /** 推荐等级的合格直推门槛及奖励比例。 */
  export interface ReferralTierRule {
    /** 奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    rate: string;
    /** 达到该推荐等级要求的合格直推人数。 */
    threshold: number;
    /** 推荐等级。 */
    tier: ReferralTier;
  }
}

export function getRegSetting() {
  return requestClient.post<SettingApi.RegSetting>('/setting/reg');
}

export function updateRegSetting(data: SettingApi.RegSetting) {
  return requestClient.post<null>('/setting/reg/update', data);
}

export function getSettingLogPage(params?: SettingApi.SettingLogQuery) {
  return requestClient.post<PageResult<SettingApi.SettingLog>>(
    '/setting/log/page',
    params,
  );
}

export function getPaymentSetting() {
  return requestClient.post<SettingApi.PaymentSetting>('/setting/payment');
}

export function updatePaymentSetting(data: SettingApi.PaymentSetting) {
  return requestClient.post<null>('/setting/payment/update', data);
}

export function getWithdrawalSetting() {
  return requestClient.post<SettingApi.WithdrawalSetting>(
    '/setting/withdrawal',
  );
}

export function updateWithdrawalSetting(
  data: SettingApi.WithdrawalSettingInput,
) {
  return requestClient.post<null>('/setting/withdrawal/update', data);
}

export function getWorkSetting() {
  return requestClient.post<SettingApi.WorkSetting>('/setting/work');
}

export function updateWorkSetting(data: SettingApi.WorkSetting) {
  return requestClient.post<null>('/setting/work/update', data);
}

export function getReferralLevelSetting() {
  return requestClient.post<SettingApi.ReferralLevelSetting>(
    '/setting/referral-level',
  );
}

export function updateReferralLevelSetting(
  data: SettingApi.ReferralLevelSetting,
) {
  return requestClient.post<null>('/setting/referral-level/update', data);
}

export function getReferralTierRules() {
  return requestClient.post<SettingApi.ReferralTierRule[]>(
    '/referral-tier/rules',
  );
}

export function updateReferralTierRules(tiers: SettingApi.ReferralTierRule[]) {
  return requestClient.post<null>('/referral-tier/update', { tiers });
}

export function getCustomerSupportSettings() {
  return requestClient.post<SettingApi.CustomerSupportSettings>(
    '/setting/customer-support/query',
  );
}

export function updateCustomerSupportSettings(
  data: SettingApi.CustomerSupportSettings,
) {
  return requestClient.post<null>('/setting/customer-support/update', data);
}
