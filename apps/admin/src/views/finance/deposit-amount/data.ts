import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { DepositAmountOptionApi } from '#/api/finance';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<DepositAmountOptionApi.DepositAmountOption> {
  return [
    {
      field: 'id',
      title: 'ID',
      width: 100,
    },
    {
      field: 'amount',
      minWidth: 180,
      title: $t('finance.fields.amount'),
    },
    {
      field: 'gift',
      minWidth: 180,
      title: $t('finance.fields.gift'),
    },
    {
      field: 'updateTime',
      slots: { default: 'updated' },
      title: $t('finance.fields.updated'),
      minWidth: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('rbacCommon.actions'),
      width: 150,
    },
  ];
}
