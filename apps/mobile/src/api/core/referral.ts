import { requestClient } from '#/api/request';

export namespace ReferralApi {
  /** 推荐奖励档位：REGULAR 普通，GOLD 黄金，PLATINUM 铂金，DIAMOND 钻石；与 L1 至 L3 推荐层级不同。 */
  export const Tiers = ['REGULAR', 'GOLD', 'PLATINUM', 'DIAMOND'] as const;
  /** 客户推荐等级：普通、黄金、铂金或钻石。 */
  export type Tier = (typeof Tiers)[number];

  /** 推荐等级的合格直推门槛和奖励百分比。 */
  export interface TierRule {
    /** 奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    rate: string;
    /** 达到该推荐等级要求的合格直推人数。 */
    threshold: number;
    /** 推荐等级。 */
    tier: Tier;
  }

  /** 一级至三级推荐奖励的当前百分比配置。 */
  export interface LevelRates {
    /** 一级推荐奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    level1Rate: string;
    /** 二级推荐奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    level2Rate: string;
    /** 三级推荐奖励比例，百分数的十进制字符串，例如 1.00 表示 1%。 */
    level3Rate: string;
  }
}

export function getReferralTierRules() {
  return requestClient.post<ReferralApi.TierRule[]>('/referral-tier/rules');
}

export function getReferralLevelRates() {
  return requestClient.post<ReferralApi.LevelRates>('/referral-level/rates');
}
