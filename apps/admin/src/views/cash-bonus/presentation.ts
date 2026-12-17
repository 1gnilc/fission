import type { CashBonusApi } from '#/api';

import { computed } from 'vue';

import { FALLBACK_LOCALE } from '@vben/constants';
import { i18n } from '@vben/locales';

import { $t } from '#/locales';

export const cashBonusAccess = {
  estimate: 'cash-bonus:settings:estimate',
  exportParticipants: 'cash-bonus:participants:export',
  exportRewards: 'cash-bonus:rewards:export',
  participantDetail: 'cash-bonus:participants:detail',
  updateSettings: 'cash-bonus:settings:update',
};

const locale = computed(() => i18n.global.locale.value || FALLBACK_LOCALE);
const amountFormatter = computed(
  () =>
    new Intl.NumberFormat(locale.value, {
      currency: 'NGN',
      currencyDisplay: 'narrowSymbol',
      maximumFractionDigits: 2,
      minimumFractionDigits: 2,
      style: 'currency',
    }),
);
const progressFormatter = computed(
  () => new Intl.NumberFormat(locale.value, { style: 'percent' }),
);
const countFormatter = computed(() => new Intl.NumberFormat(locale.value));

function isDecimalAmount(amount: string): amount is `${number}` {
  return /^\d+(?:\.\d+)?$/u.test(amount);
}

export function formatCashBonusAmount(amount: string) {
  return isDecimalAmount(amount)
    ? amountFormatter.value.format(amount)
    : amount;
}

export function formatCashBonusProgress(progress: number) {
  return progressFormatter.value.format(progress / 100);
}

export function formatCashBonusCount(count: number) {
  return countFormatter.value.format(count);
}

export function formatCashBonusVipLevel(level: number) {
  return $t('page.vip.levelName', { level });
}

export function formatCashBonusStatus(status: CashBonusApi.ParticipantStatus) {
  return $t(`cash-bonus.status.${status}`);
}

export function formatCashBonusPhone({
  dialCode,
  phone,
}: {
  dialCode: string;
  phone: string;
}) {
  return dialCode ? `+${dialCode} ${phone}` : phone;
}

export function formatCashBonusFriendCount(count: number, target: number) {
  return `${formatCashBonusCount(count)} / ${formatCashBonusCount(target)}`;
}
