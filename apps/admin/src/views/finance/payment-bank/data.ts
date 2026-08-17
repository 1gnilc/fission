import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<FinanceApi.PaymentBank> {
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
      field: 'provider',
      minWidth: 120,
      title: $t('page.finance.paymentBank.fields.provider'),
    },
    {
      field: 'providerChannelCode',
      minWidth: 150,
      title: $t('page.finance.paymentBank.fields.providerChannelCode'),
    },
    {
      field: 'bankCode',
      minWidth: 150,
      title: $t('page.finance.paymentBank.fields.bankCode'),
    },
    {
      align: 'center',
      field: 'enabled',
      slots: { default: 'enabled' },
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
