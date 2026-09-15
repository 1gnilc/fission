import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { MarketApi } from '#/api/market';

import { $t } from '#/locales';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: $t('marketProduct.form.name'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('marketCommon.enabled'), value: 'ENABLED' },
          { label: $t('marketCommon.disabled'), value: 'DISABLED' },
        ],
      },
      fieldName: 'status',
      label: $t('marketProduct.form.status'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<MarketApi.Product> {
  return [
    {
      align: 'center',
      field: 'imageUrl',
      slots: { default: 'image' },
      title: $t('marketProduct.table.image'),
      width: 88,
    },
    {
      field: 'name',
      minWidth: 180,
      title: $t('marketProduct.table.name'),
    },
    {
      field: 'categoryName',
      minWidth: 160,
      title: $t('marketProduct.table.category'),
    },
    {
      align: 'center',
      field: 'level',
      title: $t('marketProduct.table.level'),
      width: 90,
    },
    {
      field: 'amount',
      title: $t('marketProduct.table.amount'),
      width: 150,
    },
    {
      field: 'dailyEarningRate',
      title: $t('marketProduct.table.dailyEarningRate'),
      width: 150,
    },
    {
      align: 'center',
      field: 'periodDays',
      title: $t('marketProduct.table.periodDays'),
      width: 110,
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('marketProduct.table.status'),
      width: 110,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('marketCommon.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('rbacCommon.actions'),
      width: 160,
    },
  ];
}
