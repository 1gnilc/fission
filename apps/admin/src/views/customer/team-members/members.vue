<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api';

import { onBeforeUnmount, ref } from 'vue';

import { VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import {
  downloadFileFromBlob,
  formatDate,
  getCurrentTimezone,
} from '@vben/utils';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getCustomerDescendantPage } from '#/api';
import { $t } from '#/locales';

import { useColumns } from './data';
import { createCustomerDescendantsSpreadsheet } from './export';

interface Props {
  customerId: string;
}

const props = defineProps<Props>();
const exporting = ref(false);
let active = true;

onBeforeUnmount(() => {
  active = false;
});

async function onExport() {
  if (exporting.value) return;
  exporting.value = true;
  const customerId = props.customerId;
  const title = $t('page.customer.team.title');
  const presentation = {
    columns: useColumns(),
    sheetName: title,
  };
  const timestamp = formatDate(
    new Date(),
    'YYYY-MM-DD_HHmmss',
    getCurrentTimezone(),
  );
  const fileName = `${title}_${customerId}_${timestamp}.xlsx`;
  try {
    const source = await createCustomerDescendantsSpreadsheet(
      customerId,
      presentation,
    );
    if (active) downloadFileFromBlob({ source, fileName });
  } finally {
    exporting.value = false;
  }
}

const [Grid] = useVbenVxeGrid<CustomerApi.Descendant>({
  gridOptions: {
    columns: useColumns().map(
      ({ exportValue: _exportValue, ...column }) => column,
    ),
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }) {
          const result = await getCustomerDescendantPage({
            currentPage: page.currentPage,
            customerId: props.customerId,
            pageSize: page.pageSize,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
  } satisfies VxeTableGridOptions<CustomerApi.Descendant>,
});
</script>

<template>
  <Grid>
    <template #toolbar-tools>
      <VbenButton
        size="sm"
        variant="outline"
        :disabled="exporting"
        :loading="exporting"
        @click="onExport"
      >
        <IconifyIcon icon="lucide:download" class="mr-2 size-4" />
        {{ $t('page.customer.team.export') }}
      </VbenButton>
    </template>
    <template #phone="{ row }">
      <span class="whitespace-nowrap">+{{ row.dialCode }} {{ row.phone }}</span>
    </template>
    <template #balance="{ row }">
      <span class="tabular-nums">{{ row.balance }}</span>
    </template>
    <template #depositTotal="{ row }">
      <span class="tabular-nums">{{ row.depositTotal }}</span>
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
      <span class="tabular-nums">{{ row.withdrawTotal }}</span>
    </template>
  </Grid>
</template>
