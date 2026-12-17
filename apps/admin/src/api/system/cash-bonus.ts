import type { CustomerApi } from './customer';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

const basePath = '/cash-bonus-admin';
const useInlineError = { showErrorMessage: false };

export namespace CashBonusApi {
  export const ParticipantStatuses = [
    'VIP',
    'INVITE',
    'FINAL',
    'READY',
    'PAID',
  ] as const;

  export type ParticipantStatus = (typeof ParticipantStatuses)[number];
  export type RequiredReferralTier = Exclude<
    CustomerApi.ReferralTier,
    'REGULAR'
  >;

  export interface Settings {
    enabled: boolean;
    rewardAmount: string;
    requiredVipLevel: number;
    inviteVipLevel: number;
    inviteCount: number;
    requiredReferralTier: RequiredReferralTier;
    finalVipLevel: number;
    finalInviteCount: number;
  }

  export interface Estimate {
    eligibleCustomerCount: number;
    estimatedAmount: string;
  }

  export interface Statistics {
    participantCount: number;
    todayParticipantCount: number;
    readyCount: number;
    paidCount: number;
    totalPaidAmount: string;
    todayPaidAmount: string;
  }

  interface Customer {
    customerId: string;
    phone: string;
    dialCode: string;
  }

  export interface Participant
    extends Customer, Omit<Settings, 'enabled' | 'rewardAmount'> {
    vipLevel: number;
    referralTier: CustomerApi.ReferralTier;
    qualifiedFriendCount: number;
    finalQualifiedFriendCount: number;
    status: ParticipantStatus;
    progress: number;
    joinedAt: string;
    rewardId?: null | string;
    paidAmount?: null | string;
    ledgerId?: null | string;
    paidAt?: null | string;
  }

  export interface Friend extends Customer {
    vipLevel: number;
    enabled: boolean;
    qualified: boolean;
    finalQualified: boolean;
  }

  export interface Reward extends Customer {
    rewardId: string;
    paidAmount: string;
    ledgerId: string;
    joinedAt: string;
    paidAt: string;
  }

  interface CustomerQuery extends PageParams {
    customerId?: string;
    phone?: string;
  }

  export interface ParticipantsQuery extends CustomerQuery {
    status?: ParticipantStatus;
    progress?: number;
    vipLevel?: number;
    referralTier?: CustomerApi.ReferralTier;
    joinedFrom?: string;
    joinedTo?: string;
  }

  export interface RewardsQuery extends CustomerQuery {
    minAmount?: string;
    maxAmount?: string;
    paidFrom?: string;
    paidTo?: string;
  }
}

export function getCashBonusSettings() {
  return requestClient.post<CashBonusApi.Settings>(
    `${basePath}/settings`,
    {},
    useInlineError,
  );
}

export function updateCashBonusSettings(settings: CashBonusApi.Settings) {
  return requestClient.post<null>(
    `${basePath}/settings/update`,
    settings,
    useInlineError,
  );
}

export function estimateCashBonus(settings: CashBonusApi.Settings) {
  return requestClient.post<CashBonusApi.Estimate>(
    `${basePath}/estimate`,
    settings,
    useInlineError,
  );
}

export function getCashBonusStatistics(timezone: string) {
  return requestClient.post<CashBonusApi.Statistics>(
    `${basePath}/statistics`,
    { timezone },
    useInlineError,
  );
}

export function getCashBonusParticipantsPage(
  query: CashBonusApi.ParticipantsQuery,
) {
  return requestClient.post<PageResult<CashBonusApi.Participant>>(
    `${basePath}/participants/page`,
    query,
    useInlineError,
  );
}

export function getCashBonusParticipantsExportPage(
  query: CashBonusApi.ParticipantsQuery,
) {
  return requestClient.post<PageResult<CashBonusApi.Participant>>(
    `${basePath}/participants/export`,
    query,
    useInlineError,
  );
}

export function getCashBonusParticipant(customerId: string) {
  return requestClient.post<CashBonusApi.Participant>(
    `${basePath}/participants/detail/${customerId}`,
    {},
    useInlineError,
  );
}

export function getCashBonusFriendsPage(
  query: PageParams & { customerId: string },
) {
  return requestClient.post<PageResult<CashBonusApi.Friend>>(
    `${basePath}/participants/friends/page`,
    query,
    useInlineError,
  );
}

export function getCashBonusRewardsPage(query: CashBonusApi.RewardsQuery) {
  return requestClient.post<PageResult<CashBonusApi.Reward>>(
    `${basePath}/rewards/page`,
    query,
    useInlineError,
  );
}

export function getCashBonusRewardsExportPage(
  query: CashBonusApi.RewardsQuery,
) {
  return requestClient.post<PageResult<CashBonusApi.Reward>>(
    `${basePath}/rewards/export`,
    query,
    useInlineError,
  );
}
