import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace CustomerApi {
  /** 推荐奖励档位：REGULAR 普通，GOLD 黄金，PLATINUM 铂金，DIAMOND 钻石；与 L1 至 L3 推荐层级不同。 */
  export const ReferralTiers = [
    'REGULAR',
    'GOLD',
    'PLATINUM',
    'DIAMOND',
  ] as const;

  /** 客户推荐等级：普通、黄金、铂金和钻石；与推荐关系层级不同。 */
  export type ReferralTier = (typeof ReferralTiers)[number];

  /** 管理员公司奖励或处罚的余额调整输入；不改变累计充值和提现总额。 */
  export interface BalanceAdjustmentInput {
    /** 本次调整的正数金额，NGN 十进制字符串，最多两位有效小数；增加或扣减由调用的业务操作决定。 */
    amount: string;
    /** 客户 ID，以十进制字符串传输。 */
    customerId: string;
  }

  /** 客户管理列表资料；金额和整数标识使用字符串传输。 */
  export interface Summary {
    /** 最近一次离线转为在线时的 IP 城市；尚未记录时省略，无法取得有效值时返回 unknown。 */
    activeCity?: string;
    /** 最近一次离线转为在线时的 IP 国家代码；尚未记录时省略，无法取得有效值时返回 unknown。 */
    activeCountryCode?: string;
    /** 最近一次离线转为在线时的 IP 地址；尚未记录时省略，无法取得有效值时返回 unknown。 */
    activeIp?: string;
    /** 最近一次离线转为在线时的 IP 地区；尚未记录时省略，无法取得有效值时返回 unknown。 */
    activeRegion?: string;
    /** 头像的受管图片对象键；未设置头像时省略。 */
    avatarObjectKey?: string;
    /** 头像访问地址；没有头像对象键时省略。 */
    avatarUrl?: string;
    /** 是否在新增合格直推时自动晋升推荐等级。 */
    autoTier: boolean;
    /** 当前可用余额，NGN 十进制字符串，输出至少两位小数；由余额快照提供。 */
    balance: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 平台币种 NGN，与客户电话区号无关。 */
    currency: 'NGN';
    /** 累计成功充值入账金额，NGN 十进制字符串，输出至少两位小数，不含赠金和推荐奖励。 */
    depositTotal: string;
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode: string;
    /** 直接邀请注册的客户数量，以十进制整数字符串传输。 */
    directRegistrationCount: string;
    /** 客户邮箱；未设置时省略。 */
    email?: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 客户昵称。 */
    nickname: string;
    /** 最近十五分钟内是否保有客户级活动标记；该字段本身不再按账户启用状态过滤。 */
    online: boolean;
    /** 是否已设置共享的六位数字支付密码。 */
    paymentPasswordSet: boolean;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone: string;
    /** 合格直推客户数量，以十进制整数字符串传输。 */
    qualifiedCount: string;
    /** 当前真实客户统计分类；不决定登录、提现或奖励资格。 */
    realCustomer: boolean;
    /** 正常国家集合非空，且注册与活动国家都是有效两位代码并均不在集合中时为 true；unknown 不触发异常。 */
    countryAbnormal: boolean;
    /** 当前推荐等级；普通等级为 REGULAR。 */
    referralTier: ReferralTier;
    /** 注册时的 IP 城市；尚未记录时省略，无法取得有效值时返回 unknown。 */
    regCity?: string;
    /** 注册时的 IP 国家代码；尚未记录时省略，无法取得有效值时返回 unknown。 */
    regCountryCode?: string;
    /** 注册时的 IP 地址；尚未记录时省略，无法取得有效值时返回 unknown。 */
    regIp?: string;
    /** 注册时的 IP 地区；尚未记录时省略，无法取得有效值时返回 unknown。 */
    regRegion?: string;
    /** 客户账户是否启用；禁用会撤销会话并阻止客户主动操作。 */
    status: boolean;
    /** 累计已支付提现的申请金额，NGN 十进制字符串，输出至少两位小数，包含手续费。 */
    withdrawTotal: string;
  }

  /** 客户管理详情；沿用列表资料，增加邀请关系及收益率覆盖配置。 */
  export interface Detail extends Omit<Summary, 'countryAbnormal'> {
    /** 客户每日收益率覆盖值，百分数的十进制字符串，例如 1.00 表示 1%，范围 0.01%–100.00%；null 表示按产品默认值计算后续收益。 */
    dailyEarningRateOverride: null | string;
    /** 不可变的六位数字邀请码，保留前导零，不含 000000。 */
    invitationCode: string;
    /** 一级团队客户数量，十进制整数字符串。 */
    level1TeamCount: string;
    /** 二级团队客户数量，十进制整数字符串。 */
    level2TeamCount: string;
    /** 三级团队客户数量，十进制整数字符串。 */
    level3TeamCount: string;
    /** 不可变的直接邀请人 ID；没有邀请人时省略。 */
    referrerId?: string;
  }

  /** 指定客户的邀请关系、推荐等级和分层团队汇总。 */
  export interface TeamInfo {
    /** 是否在新增合格直推时自动晋升推荐等级。 */
    autoTier: boolean;
    /** 直接邀请注册的客户数量，以十进制整数字符串传输。 */
    directRegistrationCount: string;
    /** 不可变的六位数字邀请码，保留前导零，不含 000000。 */
    invitationCode: string;
    /** 1 级团队曾有已支付充值的客户数量，十进制整数字符串；不等同于合格直推。 */
    level1EverDepositedCustomerCount: string;
    /** 1 级团队客户数量，十进制整数字符串。 */
    level1TeamCount: string;
    /** 2 级团队曾有已支付充值的客户数量，十进制整数字符串；不等同于合格直推。 */
    level2EverDepositedCustomerCount: string;
    /** 2 级团队客户数量，十进制整数字符串。 */
    level2TeamCount: string;
    /** 3 级团队曾有已支付充值的客户数量，十进制整数字符串；不等同于合格直推。 */
    level3EverDepositedCustomerCount: string;
    /** 3 级团队客户数量，十进制整数字符串。 */
    level3TeamCount: string;
    /** 合格直推客户数量，以十进制整数字符串传输。 */
    qualifiedCount: string;
    /** 当前推荐等级；普通等级为 REGULAR。 */
    referralTier: ReferralTier;
  }

  /** 管理员查看的某一级团队客户资料，保留完整电话身份。 */
  export interface TeamCustomer {
    /** 累计成功充值入账金额，NGN 十进制字符串，输出至少两位小数，不含赠金和推荐奖励。 */
    depositTotal: string;
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 客户昵称。 */
    nickname: string;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone: string;
    /** 是否为当前客户的合格直推；仅查询 L1 时返回，L2、L3 省略。 */
    qualified?: boolean;
    /** 当前真实客户统计分类；不决定登录、提现或奖励资格。 */
    realCustomer: boolean;
    /** 客户注册时间，ISO 8601 UTC 时间。 */
    registrationTime: string;
    /** 团队客户账户是否启用。 */
    status: boolean;
    /** 累计已支付提现的申请金额，NGN 十进制字符串，输出至少两位小数，包含手续费。 */
    withdrawTotal: string;
  }

  /** 指定客户某一级团队的分页条件。 */
  export interface TeamQuery extends PageParams {
    /** 客户 ID，以十进制字符串传输。 */
    customerId: string;
    /** 相对指定客户的推荐层级，仅允许 1、2、3。 */
    level: 1 | 2 | 3;
  }

  /** 客户唯一保存的提现银行账户；未绑定时整个查询结果为 null。 */
  export interface WithdrawalAccount {
    /** 银行账户持有人姓名。 */
    accountHolder: string;
    /** 银行账号，使用字符串保留前导零；与银行 ID 共同构成账户身份。 */
    accountNumber: string;
    /** 保存的银行仍存在且启用时为 true；否则不可用于新提现。 */
    available: boolean;
    /** 当前支付银行名称；银行不存在时为 null。 */
    bankName: null | string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 支付银行 ID，以十进制字符串传输。 */
    paymentBankId: string;
  }

  /** 管理员替换客户已保存提现账户的输入；不改变已有提现的收款人快照。 */
  export interface WithdrawalAccountInput {
    /** 银行账户持有人姓名。 */
    accountHolder: string;
    /** 银行账号，使用字符串保留前导零；与银行 ID 共同构成账户身份。 */
    accountNumber: string;
    /** 客户 ID，以十进制字符串传输。 */
    customerId: string;
    /** 支付银行 ID，以十进制字符串传输。 */
    paymentBankId: string;
  }

  /** 客户列表的可选筛选条件；省略条件表示不筛选对应字段。 */
  export interface Query extends PageParams {
    /** 按国际电话区号筛选，不含 +；省略时不限定。 */
    dialCode?: string;
    /** 按客户昵称筛选；省略时不限定。 */
    nickname?: string;
    /** 按本地手机号筛选；省略时不限定。 */
    phone?: string;
    /** 按当前真实客户统计分类筛选；省略时不限定。 */
    realCustomer?: boolean;
    /** 按账户启用状态筛选；省略时不限定。 */
    status?: boolean;
  }
}

export function getCustomerPage(params?: CustomerApi.Query) {
  return requestClient.post<PageResult<CustomerApi.Summary>>(
    '/customer/page',
    params,
  );
}

export function getCustomerInfo(customerId: string) {
  return requestClient.get<CustomerApi.Detail>(
    `/customer/info/${encodeURIComponent(customerId)}`,
  );
}

export function getCustomerTeamInfo(customerId: string) {
  return requestClient.get<CustomerApi.TeamInfo>(
    `/customer/team-info/${encodeURIComponent(customerId)}`,
  );
}

export function replaceCustomerPassword(
  customerId: string,
  newPassword: string,
) {
  return requestClient.post<null>('/customer/password/replace', {
    customerId,
    newPassword,
  });
}

export function resetCustomerPaymentPassword(customerId: string) {
  return requestClient.post<null>('/customer/payment-password/reset', {
    customerId,
  });
}

export function updateCustomerStatus(customerId: string, status: boolean) {
  return requestClient.post<null>('/customer/status/update', {
    customerId,
    status,
  });
}

export function updateCustomerRealCustomer(
  customerId: string,
  realCustomer: boolean,
) {
  return requestClient.post<null>('/customer/real-customer/update', {
    customerId,
    realCustomer,
  });
}

export function getCustomerTeamPage(params: CustomerApi.TeamQuery) {
  return requestClient.post<PageResult<CustomerApi.TeamCustomer>>(
    '/customer/team/page',
    params,
  );
}

export function updateCustomerDailyEarningRate(
  customerId: string,
  dailyEarningRateOverride: null | string,
) {
  return requestClient.post<null>('/customer/daily-earning-rate/update', {
    customerId,
    dailyEarningRateOverride,
  });
}

export function getCustomerWithdrawalAccount(customerId: string) {
  return requestClient.post<CustomerApi.WithdrawalAccount | null>(
    `/customer/withdrawal-account/${encodeURIComponent(customerId)}`,
  );
}

export function saveCustomerWithdrawalAccount(
  data: CustomerApi.WithdrawalAccountInput,
) {
  return requestClient.post<CustomerApi.WithdrawalAccount>(
    '/customer/withdrawal-account/save',
    data,
  );
}

export function addCustomerBalance(data: CustomerApi.BalanceAdjustmentInput) {
  return requestClient.post<null>('/customer/balance/add', data);
}

export function deductCustomerBalance(
  data: CustomerApi.BalanceAdjustmentInput,
) {
  return requestClient.post<null>('/customer/balance/deduct', data);
}

export function updateCustomerReferralTier(
  customerId: string,
  tier: CustomerApi.ReferralTier,
) {
  return requestClient.post<null>(
    `/customer-referral-tier/update/${encodeURIComponent(customerId)}`,
    { tier },
  );
}

export function enableCustomerAutomaticTier(customerId: string) {
  return requestClient.post<null>(
    `/customer-referral-tier/automatic/${encodeURIComponent(customerId)}`,
  );
}
