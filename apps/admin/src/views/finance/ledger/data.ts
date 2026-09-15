import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';

import { LedgerApi } from '#/api/finance';
import { $t } from '#/locales';

import {
  ledgerDirectionMessageKeys,
  ledgerTypeMessageKeys,
} from '../message-keys';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'dialCode',
      label: $t('finance.fields.dialCode'),
    },
    {
      component: 'Input',
      fieldName: 'phone',
      label: $t('finance.fields.phone'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: LedgerApi.LedgerDirections.map((value) => ({
          label: $t(ledgerDirectionMessageKeys[value]),
          value,
        })),
      },
      fieldName: 'direction',
      label: $t('finance.fields.incomeExpenseType'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        filterable: true,
        options: LedgerApi.LedgerTypes.map((value) => ({
          label: $t(ledgerTypeMessageKeys[value]),
          value,
        })),
      },
      fieldName: 'type',
      label: $t('finance.fields.type'),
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
      label: $t('finance.fields.minimum'),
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
      label: $t('finance.fields.maximum'),
    },
    {
      component: 'DateTimeRange',
      componentProps: {
        clearable: true,
        endPlaceholder: $t('finance.fields.rangeEnd'),
        startPlaceholder: $t('finance.fields.rangeStart'),
      },
      fieldName: 'createdRange',
      label: $t('finance.fields.created'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<LedgerApi.LedgerEntry> {
  return [
    {
      field: 'id',
      title: 'ID',
      width: 100,
    },
    {
      field: 'customerId',
      minWidth: 170,
      slots: { default: 'customer' },
      title: $t('finance.fields.customer'),
    },
    {
      field: 'type',
      minWidth: 200,
      slots: { default: 'type' },
      title: $t('finance.fields.type'),
    },
    {
      align: 'center',
      field: 'direction',
      slots: { default: 'direction' },
      title: $t('finance.fields.direction'),
      width: 110,
    },
    {
      field: 'amount',
      title: $t('finance.fields.amount'),
      width: 130,
    },
    {
      field: 'balanceBefore',
      title: $t('finance.fields.balanceBefore'),
      width: 140,
    },
    {
      field: 'balanceAfter',
      title: $t('finance.fields.balanceAfter'),
      width: 140,
    },
    {
      field: 'remark',
      minWidth: 180,
      title: $t('finance.fields.remark'),
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('finance.fields.created'),
      width: 180,
    },
  ];
}
