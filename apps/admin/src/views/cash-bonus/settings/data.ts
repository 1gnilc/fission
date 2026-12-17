import type { CashBonusApi } from '#/api';

import { $t } from '#/locales';
import { canonicalizeAmount } from '#/utils/amount';
import { VIP_LEVELS } from '#/utils/vip';
import { useReferralTierOptions } from '#/views/customer/data';

import {
  formatCashBonusAmount,
  formatCashBonusCount,
  formatCashBonusVipLevel,
} from '../presentation';

type SettingField = keyof CashBonusApi.Settings;
type CountField = 'finalInviteCount' | 'inviteCount';

export type SettingsDraft = Omit<CashBonusApi.Settings, CountField> &
  Record<CountField, string>;
type SettingErrors = Partial<Record<SettingField, string>>;

export const settingDefinitions = [
  { field: 'enabled', name: 'CASH_BONUS_ENABLED' },
  { field: 'rewardAmount', name: 'CASH_BONUS_AMOUNT' },
  { field: 'requiredVipLevel', name: 'CASH_BONUS_VIP_LEVEL' },
  { field: 'inviteVipLevel', name: 'CASH_BONUS_INVITE_VIP_LEVEL' },
  { field: 'inviteCount', name: 'CASH_BONUS_INVITE_COUNT' },
  { field: 'requiredReferralTier', name: 'CASH_BONUS_REFERRAL_TIER' },
  { field: 'finalVipLevel', name: 'CASH_BONUS_FINAL_VIP_LEVEL' },
  { field: 'finalInviteCount', name: 'CASH_BONUS_FINAL_INVITE_COUNT' },
] as const satisfies ReadonlyArray<{ field: SettingField; name: string }>;

export function toSettingsDraft(
  settings: CashBonusApi.Settings,
): SettingsDraft {
  return {
    ...settings,
    rewardAmount:
      canonicalizeAmount(settings.rewardAmount) ?? settings.rewardAmount,
    inviteCount: String(settings.inviteCount),
    finalInviteCount: String(settings.finalInviteCount),
  };
}

export function validateSettings(draft: SettingsDraft) {
  const errors: SettingErrors = {};
  const rewardAmount = canonicalizeAmount(draft.rewardAmount);
  const validAmount =
    rewardAmount !== undefined &&
    rewardAmount !== '0.00' &&
    !/\.\d{3,}$/u.test(draft.rewardAmount);
  const inviteCount = parseCount(draft.inviteCount);
  const finalInviteCount = parseCount(draft.finalInviteCount);

  if (!validAmount) errors.rewardAmount = $t('cash-bonus.validation.amount');
  if (inviteCount === undefined)
    errors.inviteCount = $t('cash-bonus.validation.count');
  if (finalInviteCount === undefined)
    errors.finalInviteCount = $t('cash-bonus.validation.count');

  const settings: CashBonusApi.Settings | undefined =
    validAmount && inviteCount !== undefined && finalInviteCount !== undefined
      ? { ...draft, rewardAmount, inviteCount, finalInviteCount }
      : undefined;
  return { errors, settings };
}

function parseCount(value: string) {
  const count = Number(value);
  if (/^[1-9]\d*$/u.test(value) && count <= 2_147_483_647) return count;
}

export function useCashBonusVipOptions() {
  return VIP_LEVELS.slice(1).map((value) => ({
    value,
    label: formatCashBonusVipLevel(value),
  }));
}

export function useCashBonusReferralTierOptions() {
  return useReferralTierOptions().filter(
    (option) => option.value !== 'REGULAR',
  );
}

export function formatCashBonusSettingValue(
  field: SettingField,
  value: string,
) {
  switch (field) {
    case 'enabled': {
      if (value === 'false') return $t('cash-bonus.settings.disabled');
      if (value === 'true') return $t('cash-bonus.settings.enabled');
      return value;
    }
    case 'finalInviteCount':
    case 'inviteCount': {
      return /^\d+$/u.test(value) ? formatCashBonusCount(Number(value)) : value;
    }
    case 'finalVipLevel':
    case 'inviteVipLevel':
    case 'requiredVipLevel': {
      return /^\d+$/u.test(value)
        ? formatCashBonusVipLevel(Number(value))
        : value;
    }
    case 'requiredReferralTier': {
      return (
        useCashBonusReferralTierOptions().find(
          (option) => option.value === value,
        )?.label ?? value
      );
    }
    case 'rewardAmount': {
      return formatCashBonusAmount(value);
    }
  }
}

export function formatCashBonusSettingName(field: SettingField) {
  return $t(`cash-bonus.fields.${field}`);
}
