import type { CashBonusColumn } from '../records';

import type { VbenFormSchema } from '#/adapter/form';

import { formatDateTime } from '@vben/utils';

import { CashBonusApi } from '#/api';
import { $t } from '#/locales';
import { VIP_LEVELS } from '#/utils/vip';
import {
  formatReferralTier,
  useReferralTierOptions,
} from '#/views/customer/data';

import { toUtcRange } from '../../query';
import {
  formatCashBonusFriendCount,
  formatCashBonusPhone,
  formatCashBonusProgress,
  formatCashBonusStatus,
  formatCashBonusVipLevel,
} from '../presentation';
import {
  customerSearchFields,
  dateRangeField,
  normalizeCustomerFilters,
} from '../records';

export interface ParticipantFilters extends Omit<
  CashBonusApi.ParticipantsQuery,
  'joinedFrom' | 'joinedTo'
> {
  joinedRange?: (null | string | undefined)[];
}

const progressOptions = [90, 95, 96, 97, 98, 99, 100];

export function useParticipantSearchFields(): VbenFormSchema<ParticipantFilters>[] {
  return [
    ...customerSearchFields(),
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: CashBonusApi.ParticipantStatuses.map((value) => ({
          label: formatCashBonusStatus(value),
          value,
        })),
      },
      fieldName: 'status',
      label: $t('cash-bonus.fields.status'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: progressOptions.map((value) => ({
          label: formatCashBonusProgress(value),
          value,
        })),
      },
      fieldName: 'progress',
      label: $t('cash-bonus.fields.progress'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: VIP_LEVELS.map((value) => ({
          label: formatCashBonusVipLevel(value),
          value,
        })),
      },
      fieldName: 'vipLevel',
      label: $t('page.vip.level'),
    },
    {
      component: 'Select',
      componentProps: { clearable: true, options: useReferralTierOptions() },
      fieldName: 'referralTier',
      label: $t('cash-bonus.fields.referralTier'),
    },
    dateRangeField('joinedRange', $t('cash-bonus.fields.joinedAt')),
  ];
}

export function toParticipantQuery(
  filters: ParticipantFilters,
): CashBonusApi.ParticipantsQuery {
  const { from, to } = toUtcRange(filters.joinedRange);
  return {
    ...normalizeCustomerFilters(filters),
    status: filters.status ?? undefined,
    progress: filters.progress ?? undefined,
    vipLevel: filters.vipLevel ?? undefined,
    referralTier: filters.referralTier ?? undefined,
    joinedFrom: from,
    joinedTo: to,
  };
}

export function friendCountTitle(
  phase: 'final' | 'invitation',
  level?: number,
) {
  return level === undefined
    ? $t(`cash-bonus.fields.${phase}FriendCount`)
    : $t(`cash-bonus.fields.${phase}FriendsAtVip`, {
        level: formatCashBonusVipLevel(level),
      });
}

export function useParticipantColumns(
  timezone: string,
  firstRow?: CashBonusApi.Participant,
): CashBonusColumn<CashBonusApi.Participant>[] {
  return [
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
      exportValue: (row) => formatCashBonusVipLevel(row.vipLevel),
      field: 'vipLevel',
      minWidth: 90,
      title: $t('page.vip.level'),
    },
    {
      exportValue: (row) => formatReferralTier(row.referralTier),
      field: 'referralTier',
      minWidth: 120,
      title: $t('cash-bonus.fields.referralTier'),
    },
    {
      exportValue: (row) =>
        formatCashBonusFriendCount(row.qualifiedFriendCount, row.inviteCount),
      field: 'qualifiedFriendCount',
      minWidth: 150,
      slots: { header: 'invitationHeader' },
      title: friendCountTitle('invitation', firstRow?.inviteVipLevel),
    },
    {
      exportValue: (row) =>
        formatCashBonusFriendCount(
          row.finalQualifiedFriendCount,
          row.finalInviteCount,
        ),
      field: 'finalQualifiedFriendCount',
      minWidth: 150,
      slots: { header: 'finalHeader' },
      title: friendCountTitle('final', firstRow?.finalVipLevel),
    },
    {
      exportValue: (row) => formatCashBonusProgress(row.progress),
      field: 'progress',
      minWidth: 90,
      title: $t('cash-bonus.fields.progress'),
    },
    {
      exportValue: (row) => formatCashBonusStatus(row.status),
      field: 'status',
      minWidth: 145,
      slots: { default: 'status' },
      title: $t('cash-bonus.fields.status'),
    },
    {
      exportValue: (row) => formatDateTime(row.joinedAt, timezone),
      field: 'joinedAt',
      minWidth: 165,
      slots: { default: 'joinedAt' },
      title: $t('cash-bonus.fields.joinedAt'),
    },
  ];
}
