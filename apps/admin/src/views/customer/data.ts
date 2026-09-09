import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { CustomerApi } from '#/api';
import { $t } from '#/locales';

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
      component: 'Input',
      fieldName: 'nickname',
      label: $t('page.customer.filters.nickname'),
    },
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
  onAgentChange?: (
    agent: boolean,
    row: CustomerApi.Summary,
  ) => PromiseLike<boolean | undefined>,
): VxeTableGridColumns<CustomerApi.Summary> {
  return [
    {
      field: 'referrerPhone',
      minWidth: 170,
      slots: { default: 'referrerPhone' },
      title: $t('page.customer.table.referrerPhone'),
    },
    {
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('page.customer.table.phone'),
      titleSuffix: {
        content: $t('page.customer.table.countryWarning'),
      },
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onAgentChange },
        name: onAgentChange ? 'CellSwitch' : 'CellTag',
        options: [
          {
            effect: 'plain',
            label: $t('page.customer.agent.true'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('page.customer.agent.false'),
            type: 'info',
            value: false,
          },
        ],
        props: {
          activeText: $t('page.customer.agent.true'),
          'aria-label': $t('page.customer.table.agent'),
          inactiveText: $t('page.customer.agent.false'),
        },
      },
      field: 'agent',
      title: $t('page.customer.table.agent'),
      width: 100,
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
      field: 'directRegistrationCount',
      minWidth: 130,
      slots: { default: 'directCount' },
      title: $t('page.customer.table.directCount'),
      titleSuffix: {
        content: $t('page.customer.table.directCountHint'),
      },
    },
    {
      field: 'balance',
      minWidth: 130,
      slots: { default: 'balance' },
      title: $t('page.customer.table.balance'),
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
      field: 'lastActiveTime',
      formatter: 'formatDateTime',
      title: $t('page.customer.table.lastActiveTime'),
      width: 180,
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
      width: 180,
    },
  ];
}
