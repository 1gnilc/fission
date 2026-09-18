import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { CustomerApi } from '#/api/customer';
import { $t } from '#/locales';

/** 管理员余额操作：ADD 发放公司奖励，DEDUCT 执行处罚。 */
export type CustomerBalanceOperation = 'ADD' | 'DEDUCT';

const referralTierMessageKeys = {
  DIAMOND: 'referralTiers.DIAMOND',
  GOLD: 'referralTiers.GOLD',
  PLATINUM: 'referralTiers.PLATINUM',
  REGULAR: 'referralTiers.REGULAR',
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
      label: $t('customer.filters.dialCode'),
    },
    {
      component: 'Input',
      fieldName: 'phone',
      label: $t('customer.filters.phone'),
    },
    {
      component: 'Input',
      fieldName: 'nickname',
      label: $t('customer.filters.nickname'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('rbacCommon.enabled'), value: true },
          { label: $t('rbacCommon.disabled'), value: false },
        ],
      },
      fieldName: 'status',
      label: $t('customer.filters.status'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('customer.realCustomer.true'), value: true },
          { label: $t('customer.realCustomer.false'), value: false },
        ],
      },
      fieldName: 'realCustomer',
      label: $t('customer.filters.realCustomer'),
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
  return [
    {
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('customer.table.phone'),
      titleSuffix: {
        content: $t('customer.table.countryWarning'),
      },
    },
    {
      align: 'center',
      field: 'online',
      slots: { default: 'online' },
      title: $t('customer.table.online'),
      width: 100,
    },
    {
      field: 'referralTier',
      minWidth: 130,
      slots: { default: 'referralTier' },
      title: $t('customer.table.referralTier'),
    },
    {
      field: 'directRegistrationCount',
      minWidth: 130,
      slots: { default: 'directCount' },
      title: $t('customer.table.directCount'),
      titleSuffix: {
        content: $t('customer.table.directCountHint'),
      },
    },
    {
      field: 'balance',
      minWidth: 130,
      slots: { default: 'balance' },
      title: $t('customer.table.balance'),
    },
    {
      field: 'depositTotal',
      minWidth: 140,
      slots: { default: 'depositTotal' },
      title: $t('customer.table.depositTotal'),
    },
    {
      field: 'withdrawTotal',
      minWidth: 140,
      slots: { default: 'withdrawTotal' },
      title: $t('customer.table.withdrawTotal'),
    },
    {
      field: 'activeIp',
      minWidth: 220,
      showOverflow: 'tooltip',
      slots: { default: 'activeNetwork' },
      title: $t('customer.table.activeNetwork'),
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onRealCustomerChange },
        name: onRealCustomerChange ? 'CellSwitch' : 'CellTag',
        options: [
          {
            effect: 'plain',
            label: $t('customer.realCustomer.true'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('customer.realCustomer.false'),
            type: 'info',
            value: false,
          },
        ],
        props: {
          activeText: $t('customer.realCustomer.true'),
          'aria-label': $t('customer.table.realCustomer'),
          inactiveText: $t('customer.realCustomer.false'),
        },
      },
      field: 'realCustomer',
      title: $t('customer.table.realCustomer'),
      width: 110,
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onStatusChange },
        name: onStatusChange ? 'CellSwitch' : 'CellTag',
        props: {
          'aria-label': $t('customer.table.status'),
        },
      },
      field: 'status',
      title: $t('customer.table.status'),
      width: 100,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('customer.table.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('rbacCommon.actions'),
      width: 180,
    },
  ];
}
