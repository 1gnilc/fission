import type { Ref } from 'vue';

import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { PaymentChannelApi } from '#/api/finance';

import { DepositApi } from '#/api/finance';
import { $t } from '#/locales';

import {
  depositSourceMessageKeys,
  depositStatusMessageKeys,
} from '../message-keys';

export { useCallbackColumns } from '../components/payment-evidence-data';

const dateTimeRangeComponentProps = {
  clearable: true,
  endPlaceholder: $t('page.finance.fields.rangeEnd'),
  startPlaceholder: $t('page.finance.fields.rangeStart'),
} as const;

export function useGridFormSchema(
  channels: Ref<PaymentChannelApi.PaymentChannel[]>,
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
        options: DepositApi.DepositStatuses.map((value) => ({
          label: $t(depositStatusMessageKeys[value]),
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
        options: DepositApi.DepositSources.map((value) => ({
          label: $t(depositSourceMessageKeys[value]),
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

export function useColumns(): VxeTableGridColumns<DepositApi.Deposit> {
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
      slots: { default: 'paymentChannel' },
      title: $t('page.finance.fields.paymentChannel'),
    },
    {
      align: 'center',
      field: 'status',
      slots: { default: 'status' },
      title: $t('page.finance.fields.status'),
      width: 110,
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
