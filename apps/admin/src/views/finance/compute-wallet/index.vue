<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { ComputeWalletRecord } from '#/api';

import { Page } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getComputeWalletRecords } from '#/api';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
const types: ComputeWalletRecord['type'][] = [
  'TRANSFER_IN',
  'TRANSFER_OUT',
  'EARNING',
];
const [Grid] = useVbenVxeGrid<ComputeWalletRecord>({
  formOptions: {
    schema: [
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
        fieldName: 'type',
        label: $t('page.finance.fields.type'),
        componentProps: {
          clearable: true,
          options: types.map((value) => ({
            value,
            label: $t(`page.computeWallet.types.${value}`),
          })),
        },
      },
      {
        component: 'DateTimeRange',
        fieldName: 'createdRange',
        label: $t('page.finance.fields.created'),
      },
    ],
    submitOnChange: false,
  },
  gridOptions: {
    columns: [
      { field: 'id', title: 'ID', width: 90 },
      {
        field: 'customerId',
        title: $t('page.finance.fields.customer'),
        minWidth: 170,
        slots: { default: 'customer' },
      },
      {
        field: 'type',
        title: $t('page.finance.fields.type'),
        minWidth: 140,
        slots: { default: 'type' },
      },
      {
        field: 'amount',
        title: $t('page.finance.fields.amount'),
        minWidth: 130,
      },
      {
        field: 'balanceBefore',
        title: $t('page.finance.fields.balanceBefore'),
        minWidth: 140,
      },
      {
        field: 'balanceAfter',
        title: $t('page.finance.fields.balanceAfter'),
        minWidth: 140,
      },
      {
        field: 'settlementDate',
        title: $t('page.computeWallet.settlementDate'),
        minWidth: 140,
      },
      {
        field: 'settlementBalance',
        title: $t('page.computeWallet.settlementBalance'),
        minWidth: 150,
      },
      {
        field: 'earningRate',
        title: $t('page.computeWallet.rate'),
        minWidth: 140,
        slots: { default: 'rate' },
      },
      {
        field: 'createTime',
        title: $t('page.finance.fields.created'),
        minWidth: 180,
        formatter: 'formatDateTime',
      },
    ],
    height: 'auto',
    pagerConfig: {},
    rowConfig: { keyField: 'id' },
    toolbarConfig: { refresh: true, search: true, custom: true },
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          const filters = trimToNull({
            dialCode: args.dialCode,
            phone: args.phone,
          });
          const range = toUtcRange(args.createdRange);
          const result = await getComputeWalletRecords({
            ...filters,
            type: args.type,
            createdFrom: range.from,
            createdTo: range.to,
            currentPage: page.currentPage,
            pageSize: page.pageSize,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
    },
  } satisfies VxeTableGridOptions<ComputeWalletRecord>,
});
</script>
<template>
  <Page auto-content-height>
    <Grid :table-title="$t('page.computeWallet.records')">
      <template #customer="{ row }">
        +{{ row.dialCode }} {{ row.phone }}
      </template>
      <template #type="{ row }">
        {{ $t(`page.computeWallet.types.${row.type}`) }}
      </template>
      <template #rate="{ row }">
        {{ row.earningRate === null ? '—' : `${row.earningRate}%` }}
      </template>
    </Grid>
  </Page>
</template>
