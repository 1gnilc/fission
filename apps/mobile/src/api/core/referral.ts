import { requestClient } from '#/api/request';

export namespace ReferralApi {
  export const Tiers = ['REGULAR', 'GOLD', 'PLATINUM', 'DIAMOND'] as const;
  export type Tier = (typeof Tiers)[number];

  export interface TierRule {
    rate: number;
    threshold: number;
    tier: Tier;
  }

  export interface LevelRates {
    level1Rate: string;
    level2Rate: string;
    level3Rate: string;
  }
}

export function getReferralTierRules() {
  return requestClient.post<ReferralApi.TierRule[]>('/referral-tier/rules');
}

export function getReferralLevelRates() {
  return requestClient.post<ReferralApi.LevelRates>('/referral-level/rates');
}
