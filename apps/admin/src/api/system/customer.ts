import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace CustomerApi {
  export type ReferralTier = 'DIAMOND' | 'GOLD' | 'PLATINUM' | 'REGULAR';

  export interface Summary {
    avatar?: string;
    avatarUrl?: string;
    balance: string;
    createTime: string;
    currency: 'NGN';
    activeCity?: string;
    activeCountryCode?: string;
    activeIp?: string;
    activeRegion?: string;
    depositTotal: string;
    dialCode: string;
    email?: string;
    id: string;
    nickname: string;
    paymentPasswordSet: boolean;
    phone: string;
    status: boolean;
    withdrawTotal: string;
    regCity?: string;
    regCountryCode?: string;
    regIp?: string;
    regRegion?: string;
  }

  export interface Detail extends Summary {
    autoTier?: boolean;
    invitationCode?: string;
    online?: boolean;
    qualifiedCount?: string;
    referralTier?: ReferralTier;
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
