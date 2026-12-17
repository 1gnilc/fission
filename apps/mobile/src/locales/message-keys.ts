import type { Weekday } from '#/api/core';
import type { ReferralApi } from '#/api/core/referral';

const referralTierMessageKeys = {
  DIAMOND: 'team.referralTier.diamond',
  GOLD: 'team.referralTier.gold',
  PLATINUM: 'team.referralTier.platinum',
  REGULAR: 'team.referralTier.regular',
} as const satisfies Record<ReferralApi.Tier, string>;

const weekdayMessageKeys = {
  FRIDAY: 'weekdays.FRIDAY',
  MONDAY: 'weekdays.MONDAY',
  SATURDAY: 'weekdays.SATURDAY',
  SUNDAY: 'weekdays.SUNDAY',
  THURSDAY: 'weekdays.THURSDAY',
  TUESDAY: 'weekdays.TUESDAY',
  WEDNESDAY: 'weekdays.WEDNESDAY',
} as const satisfies Record<Weekday, string>;

export { referralTierMessageKeys, weekdayMessageKeys };
