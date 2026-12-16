import type { CustomerDescendantExportColumn } from './export';

import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api';

import { formatDateTime, getCurrentTimezone } from '@vben/utils';

import { $t } from '#/locales';
import {
  createVipExperienceFormatter,
  formatVipLevel,
  VIP_LEVELS,
} from '#/utils/vip';

type DescendantColumn = CustomerDescendantExportColumn &
  NonNullable<VxeTableGridColumns<CustomerApi.Descendant>>[number];

export function useColumns(): DescendantColumn[] {
  const timezone = getCurrentTimezone();
  const vipLevels = VIP_LEVELS.map((level) => formatVipLevel(level));
  const formatVipExperience = createVipExperienceFormatter();
  const vipLevel = (row: CustomerApi.Descendant) =>
    vipLevels[row.vipLevel] ?? '-';
  const vipExperience = (row: CustomerApi.Descendant) =>
    formatVipExperience(row.vipExperience);
  const realCustomer = {
    false: $t('page.customer.realCustomer.false'),
    true: $t('page.customer.realCustomer.true'),
  };
  const columns: DescendantColumn[] = [
    {
      exportValue: (row) => row.depth,
      field: 'depth',
      title: $t('page.customer.team.depth'),
      width: 100,
      align: 'center',
    },
    {
      exportValue: (row) => `+${row.dialCode} ${row.phone}`,
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('page.customer.team.phone'),
    },
    {
      exportValue: (row) =>
        row.referrerDialCode && row.referrerPhone
          ? `+${row.referrerDialCode} ${row.referrerPhone}`
          : '-',
      field: 'referrerPhone',
      minWidth: 170,
      slots: { default: 'referrerPhone' },
      title: $t('page.customer.team.referrerPhone'),
    },
    {
      exportValue: vipLevel,
      field: 'vipLevel',
      formatter: ({ row }) => vipLevel(row),
      minWidth: 130,
      title: $t('page.vip.level'),
    },
    {
      exportValue: vipExperience,
      field: 'vipExperience',
      formatter: ({ row }) => vipExperience(row),
      minWidth: 200,
      title: $t('page.vip.experience'),
    },
    {
      exportValue: (row) => row.balance,
      field: 'balance',
      minWidth: 130,
      slots: { default: 'balance' },
      title: $t('page.customer.table.balance'),
    },
    {
      exportValue: (row) => row.computeWalletBalance,
      field: 'computeWalletBalance',
      minWidth: 150,
      title: $t('page.computeWallet.balance'),
    },
    {
      exportValue: (row) => row.computeEarningTotal,
      field: 'computeEarningTotal',
      minWidth: 150,
      title: $t('page.computeWallet.earningTotal'),
    },
    {
      exportValue: (row) => row.depositTotal,
      field: 'depositTotal',
      minWidth: 140,
      slots: { default: 'depositTotal' },
      title: $t('page.customer.team.depositTotal'),
    },
    {
      exportValue: (row) => row.withdrawTotal,
      field: 'withdrawTotal',
      minWidth: 140,
      slots: { default: 'withdrawTotal' },
      title: $t('page.customer.team.withdrawTotal'),
    },
    {
      exportValue: (row) => formatDateTime(row.activeTime, timezone),
      field: 'activeTime',
      formatter: 'formatDateTime',
      title: $t('page.customer.table.activeTime'),
      width: 180,
    },
    {
      align: 'center',
      cellRender: {
        name: 'CellTag',
        options: [
          {
            effect: 'plain',
            label: realCustomer.true,
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: realCustomer.false,
            type: 'info',
            value: false,
          },
        ],
      },
      exportValue: (row) =>
        row.realCustomer ? realCustomer.true : realCustomer.false,
      field: 'realCustomer',
      title: $t('page.customer.team.realCustomer'),
      width: 110,
    },
    {
      exportValue: (row) => formatDateTime(row.registrationTime, timezone),
      field: 'registrationTime',
      formatter: 'formatDateTime',
      title: $t('page.customer.team.registrationTime'),
      width: 180,
    },
  ];
  return columns;
}
