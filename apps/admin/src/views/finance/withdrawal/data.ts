import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { FinanceApi } from '#/api';
import { $t } from '#/locales';

const dateTimeRangeComponentProps = {
  clearable: true,
  endPlaceholder: $t('page.finance.fields.rangeEnd'),
  startPlaceholder: $t('page.finance.fields.rangeStart'),
} as const;

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'dialCode',
      label: $t('page.finance.fields.dialCode'),
    },
    {
      component: 'Input',
      fieldName: 'phone',
      label: $t('page.finance.fields.phone'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: FinanceApi.WithdrawalStatuses.map((value) => ({
          label: $t(`page.finance.withdrawalStatuses.${value}`),
          value,
        })),
      },
      fieldName: 'status',
      label: $t('page.finance.fields.status'),
    },
    {
      component: 'Input',
      componentProps: {
        inputmode: 'decimal',
        min: 0,
        step: '0.01',
        type: 'number',
      },
      fieldName: 'amountMin',
      label: $t('page.finance.fields.minimum'),
    },
    {
      component: 'Input',
      componentProps: {
        inputmode: 'decimal',
        min: 0,
        step: '0.01',
        type: 'number',
      },
      fieldName: 'amountMax',
      label: $t('page.finance.fields.maximum'),
    },
    {
      component: 'DateTimeRange',
      componentProps: dateTimeRangeComponentProps,
      fieldName: 'appliedRange',
      label: $t('page.finance.fields.appliedRange'),
    },
    {
      component: 'DateTimeRange',
      componentProps: dateTimeRangeComponentProps,
      fieldName: 'reviewedRange',
      label: $t('page.finance.fields.reviewedRange'),
    },
    {
      component: 'DateTimeRange',
      componentProps: dateTimeRangeComponentProps,
      fieldName: 'paidRange',
      label: $t('page.finance.fields.paidRange'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<FinanceApi.Withdrawal> {
  return [
    {
      align: 'center',
      type: 'checkbox',
      width: 48,
    },
    {
      field: 'id',
      title: 'ID',
      width: 100,
    },
    {
      field: 'customerId',
      minWidth: 170,
      slots: { default: 'customer' },
      title: $t('page.finance.fields.customer'),
    },
    {
      field: 'withdrawalAccountId',
      minWidth: 220,
      showOverflow: false,
      slots: { default: 'bankAccount' },
      title: $t('page.finance.fields.bankAccount'),
    },
    {
      field: 'amount',
      title: $t('page.finance.fields.amount'),
      width: 130,
    },
    {
      field: 'fee',
      title: $t('page.finance.fields.fee'),
      width: 120,
    },
    {
      field: 'netAmount',
      title: $t('page.finance.fields.netAmount'),
      width: 130,
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.finance.fields.status'),
      width: 110,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.created'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 210,
    },
  ];
}
