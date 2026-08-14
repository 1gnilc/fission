import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api';

import { $t } from '#/locales';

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
  ];
}

export function useColumns(
  onStatusChange?: (
    status: boolean,
    row: CustomerApi.Summary,
  ) => PromiseLike<boolean | undefined>,
): VxeTableGridColumns<CustomerApi.Summary> {
  return [
    {
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('page.customer.table.phone'),
    },
    {
      field: 'nickname',
      minWidth: 160,
      title: $t('page.customer.table.nickname'),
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
      field: 'regIp',
      minWidth: 220,
      showOverflow: 'tooltip',
      slots: { default: 'regNetwork' },
      title: $t('page.customer.table.regNetwork'),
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
        attrs: { beforeChange: onStatusChange },
        name: onStatusChange ? 'CellSwitch' : 'CellTag',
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
      width: 150,
    },
  ];
}
