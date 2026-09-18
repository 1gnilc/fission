import type { AxiosResponse, HttpResponse } from '@vben/request';

import type { ReferralApi } from './referral';

import type { PageResult } from '#/api/pagination';

import { baseRequestClient, requestClient } from '#/api/request';

/** 一个客户独立会话的访问令牌与刷新令牌。 */
export interface CustomerSession {
  /** 当前身份会话的访问令牌。 */
  accessToken: string;
  /** 当前身份会话的刷新令牌，用于刷新或撤销本次会话。 */
  refreshToken: string;
}

/** 当前登录客户的资料、资金快照及支付密码设置状态。 */
export interface Customer {
  /** 头像的受管图片对象键；未设置头像时省略。 */
  avatarObjectKey?: string;
  /** 头像访问地址；没有头像对象键时省略。 */
  avatarUrl?: string;
  /** 当前可用余额，NGN 十进制字符串，输出至少两位小数；由余额快照提供。 */
  balance: string;
  /** 平台币种 NGN，与客户电话区号无关。 */
  currency: string;
  /** 累计成功充值入账金额，NGN 十进制字符串，输出至少两位小数，不含赠金和推荐奖励。 */
  depositTotal: string;
  /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
  dialCode: string;
  /** 客户邮箱；未设置时省略。 */
  email?: string;
  /** 不可变的六位数字邀请码，保留前导零，不含 000000。 */
  invitationCode: string;
  /** 客户昵称。 */
  nickname: string;
  /** 是否已设置共享的六位数字支付密码。 */
  paymentPasswordSet: boolean;
  /** 本地手机号，与国际电话区号共同构成客户身份。 */
  phone: string;
  /** 累计已支付提现的申请金额，NGN 十进制字符串，输出至少两位小数，包含手续费。 */
  withdrawTotal: string;
}

/** 邀请注册输入；国际区号与本地手机号构成唯一客户身份。 */
export interface CustomerRegistration {
  /** 所选国际区号；允许界面携带 +，请求发送前移除前导 +。 */
  dialCode: string;
  /** 不可变的六位数字邀请码，保留前导零，不含 000000。 */
  invitationCode: string;
  /** 登录密码，8–64 个字符、无空白，且大小写字母、数字、特殊字符至少满足三类。 */
  password: string;
  /** 本地手机号，与国际电话区号共同构成客户身份。 */
  phone: string;
}

/** 当前客户的三级团队及推荐等级概览；今日以请求给出的浏览器 UTC 偏移定义。 */
export interface TeamOverview {
  /** 是否在新增合格直推时自动晋升推荐等级。 */
  autoTier: boolean;
  /** 三级团队中曾有已支付充值的客户总人数，十进制整数字符串。 */
  everDepositedCustomerCount: string;
  /** 直接邀请注册的客户数量，以十进制整数字符串传输。 */
  directRegistrationCount: string;
  /** 不可变的六位数字邀请码，保留前导零，不含 000000。 */
  invitationCode: string;
  /** 1 级团队客户总人数，十进制整数字符串。 */
  level1Count: string;
  /** 1 级推荐奖励当前比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
  level1CommissionRate: string;
  /** 该层级推荐奖励累计收入，NGN 十进制字符串，输出至少两位小数；按余额流水的层级奖励口径统计。 */
  level1TotalEarned: string;
  /** 2 级团队客户总人数，十进制整数字符串。 */
  level2Count: string;
  /** 2 级推荐奖励当前比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
  level2CommissionRate: string;
  /** 该层级推荐奖励累计收入，NGN 十进制字符串，输出至少两位小数；按余额流水的层级奖励口径统计。 */
  level2TotalEarned: string;
  /** 3 级团队客户总人数，十进制整数字符串。 */
  level3Count: string;
  /** 3 级推荐奖励当前比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
  level3CommissionRate: string;
  /** 该层级推荐奖励累计收入，NGN 十进制字符串，输出至少两位小数；按余额流水的层级奖励口径统计。 */
  level3TotalEarned: string;
  /** 已形成一次性首充资格的直接邀请客户人数，十进制整数字符串。 */
  qualifiedDirectReferralCount: string;
  /** 当前推荐等级；普通等级为 REGULAR。 */
  referralTier: ReferralApi.Tier;
  /** 当前推荐等级的奖励比例，百分数的十进制字符串，例如 1.00 表示 1%；普通等级为零。 */
  currentTierRate: string;
  /** 当前是否已处于最高推荐等级。 */
  highestTier: boolean;
  /** 下一推荐等级；已是最高等级时为 null。 */
  nextTier: null | ReferralApi.Tier;
  /** 达到下一等级还缺少的合格直推人数，十进制整数字符串；最高等级时为 null。 */
  nextTierRemaining: null | string;
  /** 下一等级要求的合格直推总人数；最高等级时为 null。 */
  nextTierThreshold: null | number;
  /** 按请求中的浏览器 UTC 偏移计算，今日注册的三级团队总人数，十进制整数字符串。 */
  todayTeamSize: string;
  /** 按请求中的浏览器 UTC 偏移计算，今日首次出现已支付充值的三级团队人数，十进制整数字符串。 */
  todayNewEverDepositedCustomerCount: string;
  /** 一级至三级团队客户总人数，十进制整数字符串。 */
  totalTeamSize: string;
}

/** 客户查看的指定层级团队成员资料；昵称和含区号电话由服务端脱敏。 */
export interface TeamCustomer {
  /** 头像的受管图片对象键；未设置头像时省略。 */
  avatarObjectKey?: string;
  /** 头像访问地址；没有头像对象键时省略。 */
  avatarUrl?: string;
  /** 累计成功充值入账金额，NGN 十进制字符串，输出至少两位小数，不含赠金和推荐奖励。 */
  depositTotal: string;
  /** 服务端脱敏后的团队客户昵称。 */
  nickname: string;
  /** 服务端合并区号并脱敏后的电话号码。 */
  phone: string;
  /** 是否为当前客户的合格直推；仅查询 L1 时返回，L2、L3 省略。 */
  qualified?: boolean;
  /** 客户注册时间，ISO 8601 UTC 时间。 */
  registrationTime: string;
  /** 累计已支付提现的申请金额，NGN 十进制字符串，输出至少两位小数，包含手续费。 */
  withdrawTotal: string;
}

const REFRESH_TOKEN_HEADER = 'X-Refresh-Token';

export function login(dialCode: string, phone: string, password: string) {
  return requestClient.post<CustomerSession>('/customer/login', {
    dialCode: dialCode.replace(/^\+/, ''),
    password,
    phone,
  });
}

export function register(data: CustomerRegistration) {
  return requestClient.post<null>('/customer/register', {
    ...data,
    dialCode: data.dialCode.replace(/^\+/, ''),
  });
}

export async function refresh(refreshToken: string) {
  const response = await baseRequestClient.post<
    AxiosResponse<HttpResponse<CustomerSession>>
  >('/customer/refresh', undefined, {
    headers: { [REFRESH_TOKEN_HEADER]: refreshToken },
  });
  return response.data.data;
}

export async function logout(refreshToken: string) {
  await baseRequestClient.post<AxiosResponse<HttpResponse<null>>>(
    '/customer/logout',
    undefined,
    { headers: { [REFRESH_TOKEN_HEADER]: refreshToken } },
  );
}

export function getCustomerUserInfo() {
  return requestClient.get<Customer>('/customer/user-info');
}

/** 当前客户完整资料更新输入；省略可空字段也会清空对应资料。 */
export function updateCustomerProfile(data: {
  /** 已确认可用的受管头像对象键；null 或省略会清空头像。 */
  avatarObjectKey?: null | string;
  /** 有效邮箱；null 或省略会清空邮箱，空字符串无效。 */
  email?: null | string;
  /** 客户昵称。 */
  nickname: string;
}) {
  return requestClient.post<null>('/customer/profile/update', data);
}

/** 客户修改登录密码的输入；成功后保留已有会话。 */
export function updateCustomerPassword(data: {
  /** 用于验证当前身份的原登录密码。 */
  currentPassword: string;
  /** 新登录密码，8–64 个字符、无空白，大小写字母、数字和特殊字符至少满足三类。 */
  newPassword: string;
}) {
  return requestClient.post<null>('/customer/password/update', data);
}

/** 设置或修改共享六位数字支付密码；后续修改需验证原支付密码。 */
export function updateCustomerPaymentPassword(data: {
  /** 已有支付密码时必须提供原六位数字密码；首次设置时省略。 */
  currentPassword?: string;
  /** 新的六位数字支付密码，与登录密码独立。 */
  newPassword: string;
}) {
  return requestClient.post<null>('/customer/payment-password/update', data);
}

export function getTeamOverview() {
  return requestClient.post<TeamOverview>('/team-customer/overview', {
    timezoneOffsetMinutes: -new Date().getTimezoneOffset(),
  });
}

export function getTeamCustomers(level: 1 | 2 | 3, current = 1, size = 10) {
  return requestClient.post<PageResult<TeamCustomer>>('/team-customer/page', {
    currentPage: current,
    level,
    pageSize: size,
  });
}
