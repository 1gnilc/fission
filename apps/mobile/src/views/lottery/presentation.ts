import type { LotteryApi } from '#/api/core/lottery';

import { formatNairaString } from '#/utils/money';

export const lotteryTierMessageKeys = {
  1: 'lottery.tiers.first',
  2: 'lottery.tiers.second',
  3: 'lottery.tiers.third',
  4: 'lottery.tiers.fourth',
  5: 'lottery.tiers.fifth',
  6: 'lottery.tiers.sixth',
  7: 'lottery.tiers.seventh',
  8: 'lottery.tiers.eighth',
  9: 'lottery.tiers.ninth',
  10: 'lottery.tiers.tenth',
} satisfies Record<LotteryApi.PrizeTier, string>;

export const lotteryEntryFilters = [
  { value: 'ALL', label: 'lottery.filters.all' },
  { value: 'PENDING', label: 'lottery.filters.pending' },
  { value: 'WON', label: 'lottery.filters.won' },
  { value: 'NOT_WON', label: 'lottery.filters.notWon' },
] as const;

export type LotteryEntryFilter = (typeof lotteryEntryFilters)[number]['value'];

export function formatPrizeAmount(value: string, locale: string) {
  return formatNairaString(value, locale).replace(/\.00$/u, '');
}
