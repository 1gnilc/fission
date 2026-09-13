import type { WithdrawalQueryFormValues } from './query';

import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { WithdrawalApi } from '#/api/finance';
import { $t } from '#/locales';

import { withdrawalStatusMessageKeys } from '../message-keys';

const dateTimeRangeComponentProps = {
  clearable: true,
  endPlaceholder: $t('page.finance.fields.rangeEnd'),
  startPlaceholder: $t('page.finance.fields.rangeStart'),
} as const;

export function useGridFormSchema(): VbenFormSchema<WithdrawalQueryFormValues>[] {
  return [
    {
      component: 'Input',
      fieldName: 'transactionNo',
      label: $t('page.finance.fields.transactionNo'),
    },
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
        options: WithdrawalApi.WithdrawalStatuses.map((value) => ({
          label: $t(withdrawalStatusMessageKeys[value]),
          value,
        })),
      },
      fieldName: 'status',
      label: $t('page.finance.fields.status'),
    },
    {
      component: 'Input',
      componentProps: {
        inputmode: 'numeric',
        min: 0,
        step: '1',
        type: 'number',
      },
      fieldName: 'amountMin',
      label: $t('page.finance.fields.minimum'),
    },
    {
      component: 'Input',
      componentProps: {
        inputmode: 'numeric',
        min: 0,
        step: '1',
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

export function useColumns(): VxeTableGridColumns<WithdrawalApi.WithdrawalRecord> {
  return [
    {
      field: 'id',
      title: 'ID',
      width: 80,
    },
    {
      field: 'transactionNo',
      minWidth: 230,
      title: $t('page.finance.fields.transactionNo'),
    },
    {
      field: 'customerId',
      minWidth: 170,
      slots: { default: 'customer' },
      title: $t('page.finance.fields.customer'),
    },
    {
      field: 'bankName',
      minWidth: 220,
      showOverflow: false,
      slots: { default: 'bankAccount' },
      title: $t('page.finance.fields.bankAccount'),
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.finance.fields.status'),
      width: 110,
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
      width: 200,
    },
  ];
}
