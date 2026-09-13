<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { LedgerApi } from '#/api/finance';

import { ref } from 'vue';

import { Page } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import { ElAlert, ElButton, ElTag } from 'element-plus';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getAdminLedgerPage } from '#/api/finance';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import {
  ledgerDirectionMessageKeys,
  ledgerTypeMessageKeys,
} from '../message-keys';
import { useColumns, useGridFormSchema } from './data';

const loadFailed = ref(false);

const [Grid, gridApi] = useVbenVxeGrid<LedgerApi.LedgerEntry>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
    collapsed: true,
  },
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          loadFailed.value = false;
          const filters = trimToNull({
            amountMax: args.amountMax,
            amountMin: args.amountMin,
            dialCode: args.dialCode,
            phone: args.phone,
          });
          const createdRange = toUtcRange(args.createdRange);
          try {
            const result = await getAdminLedgerPage({
              amountMax: filters.amountMax,
              amountMin: filters.amountMin,
              createdFrom: createdRange.from,
              createdTo: createdRange.to,
              currentPage: page.currentPage,
              dialCode: filters.dialCode,
              direction: args.direction,
              pageSize: page.pageSize,
              phone: filters.phone,
              type: args.type,
            });
            return { list: result.list, total: result.totalCount };
          } catch (error) {
            loadFailed.value = true;
            throw error;
          }
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: {
      custom: true,
      refresh: true,
      search: true,
      zoom: true,
    },
  } as VxeTableGridOptions<LedgerApi.LedgerEntry>,
});

function onRetry() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <ElAlert
      v-if="loadFailed"
      :title="$t('page.finance.messages.loadFailed')"
      type="error"
      show-icon
    >
      <ElButton @click="onRetry">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <Grid :table-title="$t('page.finance.ledger.title')">
      <template #customer="{ row }">
        +{{ row.dialCode }} {{ row.phone }}
      </template>

      <template #type="{ row }">
        {{ $t(ledgerTypeMessageKeys[row.type]) }}
      </template>

      <template #direction="{ row }">
        <ElTag :type="row.direction === 'INCOME' ? 'success' : 'danger'">
          {{ $t(ledgerDirectionMessageKeys[row.direction]) }}
        </ElTag>
      </template>
    </Grid>
  </Page>
</template>
