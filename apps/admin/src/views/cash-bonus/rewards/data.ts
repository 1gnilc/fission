import type { CashBonusColumn } from '../records';

import type { VbenFormSchema } from '#/adapter/form';
import type { CashBonusApi } from '#/api';

import { formatDateTime } from '@vben/utils';

import { z } from '#/adapter/form';
import { $t } from '#/locales';
import { NON_NEGATIVE_AMOUNT_PATTERN } from '#/utils/amount';

import { toUtcRange } from '../../query';
import { formatCashBonusAmount, formatCashBonusPhone } from '../presentation';
import {
  customerSearchFields,
  dateRangeField,
  normalizeCustomerFilters,
} from '../records';

export interface RewardFilters extends Omit<
  CashBonusApi.RewardsQuery,
  'paidFrom' | 'paidTo'
> {
  paidRange?: (null | string | undefined)[];
}

export function useRewardSearchFields(): VbenFormSchema<RewardFilters>[] {
  const optionalAmount = z
    .string()
    .trim()
    .refine(
      (value) => value === '' || NON_NEGATIVE_AMOUNT_PATTERN.test(value),
      { error: () => $t('page.finance.validation.nonNegativeAmount') },
    )
    .nullish();
  return [
    ...customerSearchFields(),
    {
      component: 'Input',
      componentProps: { inputmode: 'decimal' },
      fieldName: 'minAmount',
      label: $t('cash-bonus.rewards.minAmount'),
      rules: optionalAmount,
    },
    {
      component: 'Input',
      componentProps: { inputmode: 'decimal' },
      fieldName: 'maxAmount',
      label: $t('cash-bonus.rewards.maxAmount'),
      rules: optionalAmount,
    },
    dateRangeField('paidRange', $t('cash-bonus.fields.paidAt')),
  ];
}

export function toRewardQuery(
  filters: RewardFilters,
): CashBonusApi.RewardsQuery {
  const { from, to } = toUtcRange(filters.paidRange);
  return {
    ...normalizeCustomerFilters(filters),
    minAmount: filters.minAmount?.trim() || undefined,
    maxAmount: filters.maxAmount?.trim() || undefined,
    paidFrom: from,
    paidTo: to,
  };
}

export function useRewardColumns(
  timezone: string,
): CashBonusColumn<CashBonusApi.Reward>[] {
  return [
    {
      exportValue: (row) => row.rewardId,
      field: 'rewardId',
      minWidth: 135,
      title: $t('cash-bonus.fields.rewardId'),
    },
    {
      exportValue: (row) => row.customerId,
      field: 'customerId',
      minWidth: 110,
      title: $t('cash-bonus.fields.customerId'),
    },
    {
      exportValue: formatCashBonusPhone,
      field: 'phone',
      minWidth: 145,
      title: $t('cash-bonus.fields.phone'),
    },
    {
      exportValue: (row) => formatCashBonusAmount(row.paidAmount),
      field: 'paidAmount',
      minWidth: 145,
      title: $t('cash-bonus.fields.paidAmount'),
    },
    {
      exportValue: (row) => row.ledgerId,
      field: 'ledgerId',
      minWidth: 145,
      title: $t('cash-bonus.fields.ledgerId'),
    },
    {
      exportValue: (row) => formatDateTime(row.joinedAt, timezone),
      field: 'joinedAt',
      minWidth: 165,
      slots: { default: 'joinedAt' },
      title: $t('cash-bonus.fields.joinedAt'),
    },
    {
      exportValue: (row) => formatDateTime(row.paidAt, timezone),
      field: 'paidAt',
      minWidth: 165,
      slots: { default: 'paidAt' },
      title: $t('cash-bonus.fields.paidAt'),
    },
  ];
}
