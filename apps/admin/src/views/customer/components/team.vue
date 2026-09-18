<script setup lang="ts">
import type {
  VxeTableGridColumns,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api/customer';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getCustomerTeamPage } from '#/api/customer';
import { $t } from '#/locales';

/** 某个客户指定推荐层级的团队分页展示输入。 */
interface Props {
  /** 客户 ID，以十进制字符串传输。 */
  customerId: string;
  /** 相对目标客户的推荐层级，仅 1、2、3。 */
  level: 1 | 2 | 3;
}

const props = defineProps<Props>();

function useColumns(): VxeTableGridColumns<CustomerApi.TeamCustomer> {
  const columns: VxeTableGridColumns<CustomerApi.TeamCustomer> = [
    {
      field: 'phone',
      minWidth: 170,
      slots: { default: 'phone' },
      title: $t('customer.team.phone'),
    },
    {
      field: 'nickname',
      minWidth: 150,
      title: $t('customer.team.nickname'),
    },
    {
      align: 'center',
      cellRender: {
        name: 'CellTag',
        options: [
          {
            effect: 'plain',
            label: $t('customer.realCustomer.true'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('customer.realCustomer.false'),
            type: 'info',
            value: false,
          },
        ],
      },
      field: 'realCustomer',
      title: $t('customer.team.realCustomer'),
      width: 110,
    },
    {
      align: 'center',
      cellRender: { name: 'CellTag' },
      field: 'status',
      title: $t('customer.team.status'),
      width: 100,
    },
    {
      field: 'depositTotal',
      minWidth: 140,
      slots: { default: 'depositTotal' },
      title: $t('customer.team.depositTotal'),
    },
    {
      field: 'withdrawTotal',
      minWidth: 140,
      slots: { default: 'withdrawTotal' },
      title: $t('customer.team.withdrawTotal'),
    },
    {
      field: 'registrationTime',
      formatter: 'formatDateTime',
      title: $t('customer.team.registrationTime'),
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
            label: $t('customer.team.qualified'),
            type: 'success',
            value: true,
          },
          {
            effect: 'plain',
            label: $t('customer.team.unqualified'),
            type: 'info',
            value: false,
          },
        ],
      },
      field: 'qualified',
      title: $t('customer.team.qualifiedDirect'),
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
    <template #withdrawTotal="{ row }">
      <span class="tabular-nums">NGN {{ row.withdrawTotal }}</span>
    </template>
  </Grid>
</template>
