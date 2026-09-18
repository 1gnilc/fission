import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { $t } from '#/locales';

import { paymentProviderOptions } from '../payment-provider-options';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: $t('page.finance.fields.name'),
    },
    {
      component: 'Input',
      fieldName: 'symbol',
      label: $t('page.finance.paymentBank.fields.symbol'),
    },
    {
      component: 'Input',
      fieldName: 'bankCode',
      label: $t('page.finance.paymentBank.fields.bankCode'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: paymentProviderOptions,
      },
      fieldName: 'provider',
      label: $t('page.finance.fields.provider'),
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
      fieldName: 'enabled',
      label: $t('page.finance.fields.status'),
    },
  ];
}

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
      field: 'symbol',
      minWidth: 150,
      title: $t('page.finance.paymentBank.fields.symbol'),
    },
    {
      field: 'providerBankCodes',
      minWidth: 260,
      showOverflow: false,
      slots: { default: 'providerBankCodes' },
      title: $t('page.finance.paymentBank.fields.providerBankCodes'),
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
