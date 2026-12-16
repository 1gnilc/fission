import type { VipLevelProgress } from '#/api/core';

import { useI18n } from 'vue-i18n';

import { parseNairaMinorUnits } from '#/utils/money';

function formatVipExperience(value: string, locale: string) {
  const minorUnits = parseNairaMinorUnits(value) ?? 0n;
  const numberFormat = new Intl.NumberFormat(locale);
  const integer = numberFormat.format(minorUnits / 100n);
  const fraction = minorUnits % 100n;
  if (fraction === 0n) return integer;

  const separator = numberFormat
    .formatToParts(0.1)
    .find((part) => part.type === 'decimal')?.value;
  const digits = fraction.toString().padStart(2, '0').replace(/0$/u, '');
  return `${integer}${separator ?? '.'}${digits}`;
}

export function getNextVipProgress(progress: VipLevelProgress) {
  const { nextVipLevel, remainingExperience } = progress;
  if (nextVipLevel === undefined || remainingExperience === undefined) return;

  const rule = progress.rules.find(({ vipLevel }) => vipLevel === nextVipLevel);
  if (!rule) return;

  const threshold = parseNairaMinorUnits(rule.experienceThreshold);
  const experience = parseNairaMinorUnits(progress.vipExperience);
  if (!threshold || experience === undefined) return;

  const percentage =
    Math.min(Number((experience * 10_000n) / threshold), 10_000) / 100;
  return { nextVipLevel, percentage, remainingExperience };
}

export function useVipLevelFormat() {
  const { locale, t } = useI18n();
  return {
    experience: (value: string) => formatVipExperience(value, locale.value),
    level: (level: number) =>
      level === 0 ? t('vipLevel.standard') : t('vipLevel.level', { level }),
  };
}
