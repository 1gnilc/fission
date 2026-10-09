import type { AxiosResponse, HttpResponse } from '@vben/request';

import type { ReferralApi } from './referral';

import { baseRequestClient, requestClient } from '#/api/request';

export interface CustomerSession {
  accessToken: string;
  refreshToken: string;
}

export interface Customer {
  avatar?: string;
  avatarUrl?: string;
  balance?: string;
  computeWalletBalance?: string;
  computeEarningTotal?: string;
  currency?: string;
  depositTotal?: string;
  dialCode: string;
  email?: string;
  invitationCode?: string;
  nickname: string;
  paymentPasswordSet?: boolean;
  phone: string;
  withdrawTotal?: string;
}

export interface CustomerRegistration {
  dialCode: string;
  invitationCode: string;
  password: string;
  phone: string;
}

export interface TeamOverview {
  autoTier?: boolean;
  everDepositedCustomerCount: string;
  directRegistrationCount: string;
  invitationCode: string;
  level1Count: string;
  level1CommissionRate: string;
  level1TotalEarned: string;
  level2Count: string;
  level2CommissionRate: string;
  level2TotalEarned: string;
  level3Count: string;
  level3CommissionRate: string;
  level3TotalEarned: string;
  qualifiedDirectReferralCount: string;
  referralTier?: ReferralApi.Tier;
  currentTierRate?: string;
  highestTier?: boolean;
  nextTier?: string;
  nextTierRemaining?: string;
  nextTierThreshold?: string;
  todayTeamSize: string;
  todayNewEverDepositedCustomerCount: string;
  totalTeamSize: string;
}

export interface TeamCustomer {
  avatar?: string;
  avatarUrl?: string;
  depositTotal: string;
  nickname: string;
  phone: string;
  qualified?: boolean;
  registrationTime: string;
  withdrawTotal: string;
}

export interface PageResult<T> {
  currentPage: number;
  list: T[];
  pageSize: number;
  totalCount: number;
  totalPage: number;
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

export function updateCustomerProfile(data: {
  avatar?: null | string;
  email?: null | string;
  nickname: string;
}) {
  return requestClient.post<null>('/customer/profile/update', data);
}

export function updateCustomerPassword(data: {
  currentPassword: string;
  newPassword: string;
}) {
  return requestClient.post<null>('/customer/password/update', data);
}

export function updateCustomerPaymentPassword(data: {
  currentPassword?: string;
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
