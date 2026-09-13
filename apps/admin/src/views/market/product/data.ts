import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { MarketApi } from '#/api/market';

import { $t } from '#/locales';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: $t('page.marketProduct.form.name'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('page.marketCommon.enabled'), value: 'ENABLED' },
          { label: $t('page.marketCommon.disabled'), value: 'DISABLED' },
        ],
      },
      fieldName: 'status',
      label: $t('page.marketProduct.form.status'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<MarketApi.Product> {
  return [
    {
      align: 'center',
      field: 'imageUrl',
      slots: { default: 'image' },
      title: $t('page.marketProduct.table.image'),
      width: 88,
    },
    {
      field: 'name',
      minWidth: 180,
      title: $t('page.marketProduct.table.name'),
    },
    {
      field: 'categoryName',
      minWidth: 160,
      title: $t('page.marketProduct.table.category'),
    },
    {
      align: 'center',
      field: 'level',
      title: $t('page.marketProduct.table.level'),
      width: 90,
    },
    {
      field: 'amount',
      title: $t('page.marketProduct.table.amount'),
      width: 150,
    },
    {
      field: 'dailyEarningRate',
      title: $t('page.marketProduct.table.dailyEarningRate'),
      width: 150,
    },
    {
      align: 'center',
      field: 'periodDays',
      title: $t('page.marketProduct.table.periodDays'),
      width: 110,
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.marketProduct.table.status'),
      width: 110,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.marketCommon.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 160,
    },
  ];
}
