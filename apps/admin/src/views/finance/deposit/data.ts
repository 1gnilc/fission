import type { Ref } from 'vue';

import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { FinanceApi } from '#/api';
import { $t } from '#/locales';

const dateTimeRangeComponentProps = {
  clearable: true,
  endPlaceholder: $t('page.finance.fields.rangeEnd'),
  startPlaceholder: $t('page.finance.fields.rangeStart'),
} as const;

export function useGridFormSchema(
  channels: Ref<FinanceApi.PaymentChannel[]>,
): VbenFormSchema[] {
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
        options: FinanceApi.DepositStatuses.map((value) => ({
          label: $t(`page.finance.depositStatuses.${value}`),
          value,
        })),
      },
      fieldName: 'status',
      label: $t('page.finance.fields.status'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: FinanceApi.DepositSources.map((value) => ({
          label: $t(`page.finance.depositSources.${value}`),
          value,
        })),
      },
      fieldName: 'source',
      label: $t('page.finance.fields.source'),
    },
    {
      component: 'Select',
      componentProps: () => ({
        clearable: true,
        options: channels.value.map((channel) => ({
          label: channel.title,
          value: channel.id,
        })),
      }),
      fieldName: 'paymentChannelId',
      label: $t('page.finance.fields.paymentChannel'),
    },
    {
      component: 'Input',
      componentProps: {
        inputmode: 'decimal',
        min: 0,
        step: '0.01',
        type: 'number',
      },
      fieldName: 'principalMin',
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
      fieldName: 'principalMax',
      label: $t('page.finance.fields.maximum'),
    },
    {
      component: 'DateTimeRange',
      componentProps: dateTimeRangeComponentProps,
      fieldName: 'createdRange',
      label: $t('page.finance.fields.createdRange'),
    },
    {
      component: 'DateTimeRange',
      componentProps: dateTimeRangeComponentProps,
      fieldName: 'paidRange',
      label: $t('page.finance.fields.paidRange'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<FinanceApi.Deposit> {
  return [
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
      field: 'channelTitle',
      minWidth: 150,
      title: $t('page.finance.fields.paymentChannel'),
    },
    {
      field: 'principal',
      title: $t('page.finance.fields.principal'),
      width: 130,
    },
    {
      field: 'gift',
      title: $t('page.finance.fields.gift'),
      width: 120,
    },
    {
      field: 'paidAmount',
      title: $t('page.finance.fields.paidAmount'),
      width: 140,
    },
    {
      field: 'credit',
      title: $t('page.finance.fields.credit'),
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
      align: 'center',
      field: 'source',
      slots: { default: 'source' },
      title: $t('page.finance.fields.source'),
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
      width: 220,
    },
  ];
}

export function useCallbackColumns(): VxeTableGridColumns<FinanceApi.ProviderCallbackLog> {
  return [
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.created'),
      width: 180,
    },
    {
      field: 'result',
      title: $t('page.finance.fields.result'),
      width: 140,
    },
    {
      field: 'paymentSubTransactionId',
      title: $t('page.finance.fields.paymentSubTransactionId'),
      width: 190,
    },
    {
      field: 'paymentType',
      slots: { default: 'paymentType' },
      title: $t('page.finance.fields.paymentType'),
      width: 120,
    },
    {
      field: 'outcome',
      slots: { default: 'outcome' },
      title: $t('page.finance.fields.outcome'),
      width: 120,
    },
    {
      field: 'paymentNo',
      minWidth: 190,
      title: $t('page.finance.fields.paymentNo'),
    },
    {
      field: 'amount',
      title: $t('page.finance.fields.amount'),
      width: 140,
    },
    {
      field: 'httpStatus',
      title: 'HTTP',
      width: 90,
    },
    {
      field: 'message',
      minWidth: 220,
      title: $t('page.finance.fields.message'),
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 110,
    },
  ];
}
