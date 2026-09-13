import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { PaymentTransactionApi } from '#/api/finance';
import { $t } from '#/locales';

import {
  paymentOperationMessageKeys,
  paymentTransactionStatusMessageKeys,
  paymentTransactionTypeMessageKeys,
} from '../message-keys';
import { paymentProviderOptions } from '../payment-provider-options';

const dateTimeRangeComponentProps = {
  clearable: true,
  endPlaceholder: $t('page.finance.fields.rangeEnd'),
  startPlaceholder: $t('page.finance.fields.rangeStart'),
} as const;

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'transactionNo',
      label: $t('page.finance.fields.transactionNo'),
    },
    {
      component: 'Input',
      fieldName: 'providerTransactionNo',
      label: $t('page.finance.fields.providerTransactionNo'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: PaymentTransactionApi.PaymentTransactionTypes.map((value) => ({
          label: $t(paymentTransactionTypeMessageKeys[value]),
          value,
        })),
      },
      fieldName: 'type',
      label: $t('page.finance.fields.type'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: PaymentTransactionApi.PaymentTransactionStatuses.map(
          (value) => ({
            label: $t(paymentTransactionStatusMessageKeys[value]),
            value,
          }),
        ),
      },
      fieldName: 'status',
      label: $t('page.finance.fields.status'),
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
      component: 'DateTimeRange',
      componentProps: dateTimeRangeComponentProps,
      fieldName: 'initiatedRange',
      label: $t('page.finance.fields.initiatedRange'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<PaymentTransactionApi.PaymentTransaction> {
  return [
    {
      field: 'transactionNo',
      minWidth: 230,
      title: $t('page.finance.fields.transactionNo'),
    },
    {
      field: 'type',
      slots: { default: 'type' },
      title: $t('page.finance.fields.type'),
      width: 120,
    },
    {
      field: 'refId',
      minWidth: 130,
      title: $t('page.finance.fields.reference'),
    },
    {
      field: 'operation',
      slots: { default: 'paymentOperation' },
      title: $t('page.finance.fields.paymentOperation'),
      width: 130,
    },
    {
      field: 'amount',
      title: $t('page.finance.fields.amount'),
      width: 130,
    },
    {
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.finance.fields.status'),
      width: 120,
    },
    {
      field: 'channelTitle',
      minWidth: 230,
      slots: { default: 'paymentChannel' },
      title: $t('page.finance.fields.paymentChannel'),
    },
    {
      field: 'providerTransactionNo',
      minWidth: 190,
      title: $t('page.finance.fields.providerTransactionNo'),
    },
    {
      field: 'initiatedAt',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.initiated'),
      width: 180,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.created'),
      width: 180,
    },
    {
      field: 'completionTime',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.completed'),
      width: 180,
    },
    {
      align: 'center',
      field: 'actions',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 110,
    },
  ];
}

export function paymentOperationLabel(
  operation: PaymentTransactionApi.PaymentOperation,
) {
  return $t(paymentOperationMessageKeys[operation]);
}
