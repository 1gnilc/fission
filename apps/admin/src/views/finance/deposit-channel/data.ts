import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<FinanceApi.DepositChannel> {
  return [
    {
      field: 'id',
      title: 'ID',
      width: 100,
    },
    {
      field: 'title',
      minWidth: 160,
      title: $t('page.finance.depositChannel.fields.title'),
    },
    {
      field: 'name',
      minWidth: 160,
      title: $t('page.finance.fields.name'),
    },
    {
      field: 'code',
      minWidth: 150,
      title: $t('page.finance.depositChannel.fields.identifier'),
    },
    {
      field: 'minAmount',
      title: $t('page.finance.fields.minimum'),
      width: 150,
    },
    {
      field: 'maxAmount',
      title: $t('page.finance.fields.maximum'),
      width: 150,
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.finance.fields.status'),
      width: 100,
    },
    {
      field: 'updateTime',
      slots: { default: 'updated' },
      title: $t('page.finance.fields.updated'),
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
