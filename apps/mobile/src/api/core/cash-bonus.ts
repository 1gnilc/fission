import type { PageResult } from './customer';
import type { ReferralApi } from './referral';

import { requestClient } from '#/api/request';

export namespace CashBonusApi {
  export interface Offer {
    currency: 'NGN';
    enabled: boolean;
    rewardAmount: string;
  }

  export type Outcome = 'CHANGED' | 'CLOSED' | 'INELIGIBLE';
  type UnpaidStatus = 'FINAL' | 'INVITE' | 'NEW' | 'READY' | 'VIP';

  interface VipRequirement {
    requiredVipLevel: number;
  }

  interface InviteRequirement {
    inviteCount: number;
    inviteVipLevel: number;
    qualifiedFriendCount: number;
  }

  interface FinalRequirements {
    finalInviteCount: number;
    finalQualifiedFriendCount: number;
    finalVipLevel: number;
    meetsReferralTier: boolean;
    referralTier: ReferralApi.Tier;
    requiredReferralTier: Exclude<ReferralApi.Tier, 'REGULAR'>;
  }

  export type Tasks = (
    | (FinalRequirements &
        InviteRequirement & { settingsFingerprint: string; status: 'READY' })
    | (FinalRequirements & InviteRequirement & { status: 'FINAL' })
    | (InviteRequirement & {
        nextProgress: number;
        nextRequiredCount: number;
        status: 'INVITE';
      })
    | { status: 'VIP'; vipLevel: number }
  ) &
    VipRequirement & { enabled: true; progress: number };

  interface Receipt {
    enabled: boolean;
    ledgerId: string;
    paidAmount: string;
    paidAt: string;
    progress: number;
    status: 'PAID';
  }

  export type Progress = Pick<Offer, 'currency' | 'rewardAmount'> &
    (
      | Receipt
      | Tasks
      | { enabled: false; status: UnpaidStatus }
      | { enabled: true; status: 'NEW' }
    ) & { invitationCode: string; outcome?: Outcome };

  export interface Friend {
    enabled: boolean;
    phone: string;
    qualified: boolean;
    vipLevel: number;
  }
}

export function getCashBonusOffer(signal: AbortSignal) {
  return requestClient.post<CashBonusApi.Offer>(
    '/cash-bonus/offer',
    {},
    { showErrorMessage: false, signal },
  );
}

export function getCashBonusProgress(
  signal: AbortSignal,
  checkPayment = false,
) {
  return requestClient.post<CashBonusApi.Progress>(
    '/cash-bonus/progress',
    checkPayment ? { checkPayment } : {},
    { showErrorMessage: false, signal },
  );
}

export function joinCashBonus(signal: AbortSignal) {
  return requestClient.post<CashBonusApi.Progress>(
    '/cash-bonus/join',
    {},
    { showErrorMessage: false, signal },
  );
}

export async function claimCashBonus(
  settingsFingerprint: string,
  signal: AbortSignal,
) {
  try {
    return await requestClient.post<CashBonusApi.Progress>(
      '/cash-bonus/claim',
      { settingsFingerprint },
      { showErrorMessage: false, signal },
    );
  } catch (error) {
    if (isApplicationRejection(error)) return undefined;
    throw error;
  }
}

function isApplicationRejection(error: unknown) {
  if (!error || typeof error !== 'object' || !('response' in error))
    return false;
  const { response } = error;
  const body =
    response && typeof response === 'object' && 'data' in response
      ? response.data
      : undefined;
  return (
    body !== null &&
    typeof body === 'object' &&
    'code' in body &&
    typeof body.code === 'number' &&
    body.code !== 0
  );
}

export function getCashBonusFriends(
  currentPage: number,
  pageSize: number,
  signal: AbortSignal,
) {
  return requestClient.post<PageResult<CashBonusApi.Friend>>(
    '/cash-bonus/friends/page',
    { currentPage, pageSize },
    { showErrorMessage: false, signal },
  );
}
