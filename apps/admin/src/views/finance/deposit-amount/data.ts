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
      title: $t('page.finance.fields.amount'),
    },
    {
      field: 'gift',
      minWidth: 180,
      title: $t('page.finance.fields.gift'),
    },
    {
      field: 'updateTime',
      slots: { default: 'updated' },
      title: $t('page.finance.fields.updated'),
      minWidth: 180,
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
