import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<FinanceApi.WithdrawalBank> {
  return [
    {
      field: 'id',
      title: 'ID',
      width: 100,
    },
    {
      field: 'name',
      minWidth: 160,
      title: $t('page.finance.fields.name'),
    },
    {
      field: 'code',
      minWidth: 150,
      title: $t('page.finance.fields.code'),
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.finance.fields.status'),
      width: 100,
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
