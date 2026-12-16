import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace CustomerApi {
  export const ReferralTiers = [
    'REGULAR',
    'GOLD',
    'PLATINUM',
    'DIAMOND',
  ] as const;

  export type ReferralTier = (typeof ReferralTiers)[number];

  export interface BalanceAdjustmentInput {
    amount: string;
    customerId: string;
  }

  interface VipMembership {
    vipExperience: string;
    vipLevel: number;
  }

  export interface Summary extends VipMembership {
    everDeposited: boolean;
    agent: boolean;
    activeCity?: string;
    activeCountryCode?: string;
    activeIp?: string;
    activeRegion?: string;
    avatar?: string;
    avatarUrl?: string;
    autoTier: boolean;
    balance: string;
    computeWalletBalance: string;
    computeEarningTotal: string;
    createTime: string;
    currency: 'NGN';
    depositTotal: string;
    dialCode: string;
    directRegistrationCount: string;
    email?: string;
    id: string;
    nickname: string;
    online: boolean;
    activeTime?: string;
    paymentPasswordSet: boolean;
    phone: string;
    qualifiedCount: string;
    realCustomer: boolean;
    referrerDialCode?: string;
    referrerPhone?: string;
    countryAbnormal: boolean;
    referralTier: ReferralTier;
    regCity?: string;
    regCountryCode?: string;
    regIp?: string;
    regRegion?: string;
    status: boolean;
    withdrawTotal: string;
  }

  export interface Detail extends Summary {
    dailyEarningRateOverride: null | string;
    invitationCode?: string;
    level1TeamCount: string;
    level2TeamCount: string;
    level3TeamCount: string;
    nextVipLevel?: number;
    referrerId?: string;
    remainingExperience?: string;
  }

  export interface Descendant extends VipMembership {
    activeTime?: string;
    balance: string;
    computeEarningTotal: string;
    computeWalletBalance: string;
    depth: number;
    depositTotal: string;
    dialCode: string;
    id: string;
    phone: string;
    referrerDialCode?: string;
    referrerPhone?: string;
    realCustomer: boolean;
    registrationTime: string;
    withdrawTotal: string;
  }

  export interface DescendantQuery extends PageParams {
    customerId: string;
  }

  export interface WithdrawalAccount {
    accountHolder: string;
    accountNumber: string;
    dialCode: string;
    phone: string;
    available: boolean;
    unavailableReason: null | string;
    bankName?: string;
    id: string;
    paymentBankId: string;
  }

  export interface WithdrawalAccountInput {
    accountHolder: string;
    accountNumber: string;
    dialCode: string;
    phone: string;
    customerId: string;
    paymentBankId: string;
  }

  export interface Query extends PageParams {
    dialCode?: string;
    everDeposited?: boolean;
    activeTimeFrom?: string;
    activeTimeTo?: string;
    createTimeFrom?: string;
    createTimeTo?: string;
    phone?: string;
    realCustomer?: boolean;
    status?: boolean;
    vipLevel?: number;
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

export function updateCustomerAgent(customerId: string, agent: boolean) {
  return requestClient.post<null>('/customer/agent/update', {
    agent,
    customerId,
  });
}

export function getCustomerDescendantPage(params: CustomerApi.DescendantQuery) {
  return requestClient.post<PageResult<CustomerApi.Descendant>>(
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
