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

  export interface Summary {
    activeCity?: string;
    activeCountryCode?: string;
    activeIp?: string;
    activeRegion?: string;
    avatar?: string;
    avatarUrl?: string;
    autoTier: boolean;
    balance: string;
    createTime: string;
    currency: 'NGN';
    depositTotal: string;
    dialCode: string;
    email?: string;
    id: string;
    nickname: string;
    online: boolean;
    paymentPasswordSet: boolean;
    phone: string;
    qualifiedCount: string;
    referralTier: ReferralTier;
    regCity?: string;
    regCountryCode?: string;
    regIp?: string;
    regRegion?: string;
    status: boolean;
    withdrawTotal: string;
  }

  export interface Detail extends Summary {
    invitationCode?: string;
    referrerId?: string;
  }

  export interface Query extends PageParams {
    dialCode?: string;
    nickname?: string;
    phone?: string;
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
