import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { CustomerApi } from '#/api';
import { $t } from '#/locales';
import {
  createVipExperienceFormatter,
  formatVipLevel,
  VIP_LEVELS,
} from '#/utils/vip';

export type CustomerBalanceOperation = 'ADD' | 'DEDUCT';

const referralTierMessageKeys = {
  DIAMOND: 'page.referralTiers.DIAMOND',
  GOLD: 'page.referralTiers.GOLD',
  PLATINUM: 'page.referralTiers.PLATINUM',
  REGULAR: 'page.referralTiers.REGULAR',
} satisfies Record<CustomerApi.ReferralTier, string>;

export function useReferralTierOptions() {
  return CustomerApi.ReferralTiers.map((value) => ({
    label: $t(referralTierMessageKeys[value]),
    value,
  }));
}

export function formatReferralTier(tier: CustomerApi.ReferralTier | undefined) {
  return tier ? $t(referralTierMessageKeys[tier]) : '-';
}

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'dialCode',
      label: $t('page.customer.filters.dialCode'),
    },
    {
      component: 'Input',
      fieldName: 'phone',
      label: $t('page.customer.filters.phone'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: VIP_LEVELS.map((value) => ({
          label: formatVipLevel(value),
          value,
        })),
      },
      fieldName: 'vipLevel',
      label: $t('page.vip.level'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('page.customer.depositStatus.deposited'), value: true },
          {
            label: $t('page.customer.depositStatus.notDeposited'),
            value: false,
          },
        ],
      },
      fieldName: 'everDeposited',
      label: $t('page.customer.filters.everDeposited'),
    },
    ...(['activeRange', 'registeredRange'] as const).map((fieldName) => ({
      component: 'DateTimeRange',
      componentProps: {
        clearable: true,
        startPlaceholder: $t('page.finance.fields.rangeStart'),
        endPlaceholder: $t('page.finance.fields.rangeEnd'),
      },
      fieldName,
      label: $t(`page.customer.filters.${fieldName}`),
    })),
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('page.rbacCommon.enabled'), value: true },
          { label: $t('page.rbacCommon.disabled'), value: false },
        ],
      },
      fieldName: 'status',
      label: $t('page.customer.filters.status'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('page.customer.realCustomer.true'), value: true },
          { label: $t('page.customer.realCustomer.false'), value: false },
        ],
      },
      fieldName: 'realCustomer',
      label: $t('page.customer.filters.realCustomer'),
    },
  ];
}

export function useColumns(
  onStatusChange?: (
    status: boolean,
    row: CustomerApi.Summary,
  ) => PromiseLike<boolean | undefined>,
  onRealCustomerChange?: (
    realCustomer: boolean,
    row: CustomerApi.Summary,
  ) => PromiseLike<boolean | undefined>,
): VxeTableGridColumns<CustomerApi.Summary> {
  const formatVipExperience = createVipExperienceFormatter();
  return [
    {
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('page.customer.table.phone'),
      titleSuffix: {
        content: $t('page.customer.table.phoneHint'),
      },
    },
    {
      align: 'center',
      field: 'online',
      slots: { default: 'online' },
      title: $t('page.customer.table.online'),
      width: 100,
    },
    {
      field: 'referralTier',
      minWidth: 130,
      slots: { default: 'referralTier' },
      title: $t('page.customer.table.referralTier'),
    },
    {
      field: 'vipLevel',
      formatter: ({ row }) => formatVipLevel(row.vipLevel),
      minWidth: 130,
      title: $t('page.vip.level'),
    },
    {
      field: 'vipExperience',
      formatter: ({ row }) => formatVipExperience(row.vipExperience),
      minWidth: 200,
      title: $t('page.vip.experience'),
    },
    {
      field: 'directRegistrationCount',
      minWidth: 130,
      slots: { default: 'directCount' },
      title: $t('page.customer.table.directCount'),
      titleSuffix: {
        content: $t('page.customer.table.directCountHint'),
      },
    },
    {
      field: 'referrerPhone',
      minWidth: 170,
      slots: { default: 'referrerPhone' },
      title: $t('page.customer.table.referrerPhone'),
    },
    {
      field: 'balance',
      minWidth: 130,
      slots: { default: 'balance' },
      title: $t('page.customer.table.balance'),
    },
    {
      field: 'computeWalletBalance',
      minWidth: 150,
      title: $t('page.computeWallet.balance'),
    },
    {
      field: 'computeEarningTotal',
      minWidth: 150,
      title: $t('page.computeWallet.earningTotal'),
    },
    {
      field: 'depositTotal',
      minWidth: 140,
      slots: { default: 'depositTotal' },
      title: $t('page.customer.table.depositTotal'),
    },
    {
      field: 'withdrawTotal',
      minWidth: 140,
      slots: { default: 'withdrawTotal' },
      title: $t('page.customer.table.withdrawTotal'),
    },
    {
      field: 'activeTime',
      formatter: 'formatDateTime',
      title: $t('page.customer.table.activeTime'),
      width: 180,
    },
    {
      field: 'activeIp',
      minWidth: 220,
      showOverflow: 'tooltip',
      slots: { default: 'activeNetwork' },
      title: $t('page.customer.table.activeNetwork'),
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onRealCustomerChange },
        name: onRealCustomerChange ? 'CellSwitch' : 'CellTag',
        options: [
          {
            effect: 'plain',
            label: $t('page.customer.realCustomer.true'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('page.customer.realCustomer.false'),
            type: 'info',
            value: false,
          },
        ],
        props: {
          activeText: $t('page.customer.realCustomer.true'),
          'aria-label': $t('page.customer.table.realCustomer'),
          inactiveText: $t('page.customer.realCustomer.false'),
        },
      },
      field: 'realCustomer',
      title: $t('page.customer.table.realCustomer'),
      width: 110,
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onStatusChange },
        name: onStatusChange ? 'CellSwitch' : 'CellTag',
        props: {
          'aria-label': $t('page.customer.table.status'),
        },
      },
      field: 'status',
      title: $t('page.customer.table.status'),
      width: 100,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.customer.table.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 200,
    },
  ];
}
