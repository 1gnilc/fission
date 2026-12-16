import { FALLBACK_LOCALE } from '@vben/constants';
import { i18n } from '@vben/locales';

import { $t } from '#/locales';

export const MAX_VIP_LEVEL = 10;
export const VIP_LEVELS: readonly number[] = Array.from(
  { length: MAX_VIP_LEVEL + 1 },
  (_, level) => level,
);

export function formatVipLevel(level: number) {
  return level === 0
    ? $t('page.vip.standardMember')
    : $t('page.vip.levelName', { level });
}

export function createVipExperienceFormatter() {
  const formatter = new Intl.NumberFormat(
    i18n.global.locale.value || FALLBACK_LOCALE,
    { maximumFractionDigits: 2 },
  );
  return (experience: string) => {
    const [integer = '0', fraction = ''] = experience.split('.');
    // Format the small fractional part separately to preserve all integer digits.
    return formatter
      .formatToParts(Number(`0.${fraction}`))
      .map(({ type, value }) =>
        type === 'integer' ? formatter.format(BigInt(integer)) : value,
      )
      .join('');
  };
}
