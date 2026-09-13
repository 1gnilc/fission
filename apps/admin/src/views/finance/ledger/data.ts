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
        options: LedgerApi.LedgerDirections.map((value) => ({
          label: $t(ledgerDirectionMessageKeys[value]),
          value,
        })),
      },
      fieldName: 'direction',
      label: $t('page.finance.fields.incomeExpenseType'),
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
      label: $t('page.finance.fields.type'),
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
      componentProps: {
        clearable: true,
        endPlaceholder: $t('page.finance.fields.rangeEnd'),
        startPlaceholder: $t('page.finance.fields.rangeStart'),
      },
      fieldName: 'createdRange',
      label: $t('page.finance.fields.created'),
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
      title: $t('page.finance.fields.customer'),
    },
    {
      field: 'type',
      minWidth: 200,
      slots: { default: 'type' },
      title: $t('page.finance.fields.type'),
    },
    {
      align: 'center',
      field: 'direction',
      slots: { default: 'direction' },
      title: $t('page.finance.fields.direction'),
      width: 110,
    },
    {
      field: 'amount',
      title: $t('page.finance.fields.amount'),
      width: 130,
    },
    {
      field: 'balanceBefore',
      title: $t('page.finance.fields.balanceBefore'),
      width: 140,
    },
    {
      field: 'balanceAfter',
      title: $t('page.finance.fields.balanceAfter'),
      width: 140,
    },
    {
      field: 'remark',
      minWidth: 180,
      title: $t('page.finance.fields.remark'),
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.created'),
      width: 180,
    },
  ];
}
