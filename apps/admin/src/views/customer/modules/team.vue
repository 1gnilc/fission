<script setup lang="ts">
import type {
  VxeTableGridColumns,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getCustomerTeamPage } from '#/api';
import { $t } from '#/locales';

interface Props {
  customerId: string;
  level: 1 | 2 | 3;
}

const props = defineProps<Props>();

function useColumns(): VxeTableGridColumns<CustomerApi.TeamCustomer> {
  const columns: VxeTableGridColumns<CustomerApi.TeamCustomer> = [
    {
      field: 'referrerPhone',
      minWidth: 170,
      slots: { default: 'referrerPhone' },
      title: $t('page.customer.team.referrerPhone'),
    },
    {
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('page.customer.team.phone'),
    },
    {
      field: 'nickname',
      minWidth: 150,
      title: $t('page.customer.team.nickname'),
    },
    {
      align: 'center',
      cellRender: {
        name: 'CellTag',
        options: [
          {
            effect: 'plain',
            label: $t('page.customer.realCustomer.true'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('page.customer.realCustomer.false'),
            type: 'info',
            value: false,
          },
        ],
      },
      field: 'realCustomer',
      title: $t('page.customer.team.realCustomer'),
      width: 110,
    },
    {
      align: 'center',
      cellRender: { name: 'CellTag' },
      field: 'status',
      title: $t('page.customer.team.status'),
      width: 100,
    },
    {
      field: 'depositTotal',
      minWidth: 140,
      slots: { default: 'depositTotal' },
      title: $t('page.customer.team.depositTotal'),
    },
    {
      field: 'withdrawTotal',
      minWidth: 140,
      slots: { default: 'withdrawTotal' },
      title: $t('page.customer.team.withdrawTotal'),
    },
    {
      field: 'registrationTime',
      formatter: 'formatDateTime',
      title: $t('page.customer.team.registrationTime'),
      width: 180,
    },
  ];
  if (props.level === 1) {
    columns.splice(4, 0, {
      align: 'center',
      cellRender: {
        name: 'CellTag',
        options: [
          {
            effect: 'plain',
            label: $t('page.customer.team.qualified'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('page.customer.team.unqualified'),
            type: 'info',
            value: false,
          },
        ],
      },
      field: 'qualified',
      title: $t('page.customer.team.qualifiedDirect'),
      width: 120,
    });
  }
  return columns;
}

const [Grid] = useVbenVxeGrid<CustomerApi.TeamCustomer>({
  gridOptions: {
    columns: useColumns(),
    height: 340,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }) {
          const result = await getCustomerTeamPage({
            currentPage: page.currentPage,
            customerId: props.customerId,
            level: props.level,
            pageSize: page.pageSize,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
  } as VxeTableGridOptions<CustomerApi.TeamCustomer>,
});
</script>

<template>
  <Grid>
    <template #phone="{ row }">
      <span class="whitespace-nowrap">+{{ row.dialCode }} {{ row.phone }}</span>
    </template>
    <template #depositTotal="{ row }">
      <span class="tabular-nums">NGN {{ row.depositTotal }}</span>
    </template>
    <template #referrerPhone="{ row }">
      <span class="whitespace-nowrap">
        {{
          row.referrerDialCode && row.referrerPhone
            ? `+${row.referrerDialCode} ${row.referrerPhone}`
            : '-'
        }}
      </span>
    </template>
    <template #withdrawTotal="{ row }">
      <span class="tabular-nums">NGN {{ row.withdrawTotal }}</span>
    </template>
  </Grid>
</template>
