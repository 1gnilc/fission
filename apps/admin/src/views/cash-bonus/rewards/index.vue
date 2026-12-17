<script setup lang="ts">
import type { RewardFilters } from './data';

import type { CashBonusApi, PageParams } from '#/api';

import { computed } from 'vue';

import { Page, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { useTimezoneStore } from '@vben/stores';
import { formatDateTime } from '@vben/utils';

import { ElButton } from 'element-plus';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getCashBonusRewardsExportPage, getCashBonusRewardsPage } from '#/api';
import { $t } from '#/locales';

import { cashBonusAccess } from '../presentation';
import { toGridColumns, useCashBonusRecords } from '../records';
import { toRewardQuery, useRewardColumns, useRewardSearchFields } from './data';

defineOptions({ name: 'CashBonusRewards' });

const timezoneStore = useTimezoneStore();
const title = computed(() => $t('cash-bonus.rewards.title'));
const { canExport, exporting, exportMatches, loadFailed, query } =
  useCashBonusRecords(getCashBonusRewardsPage, getCashBonusRewardsExportPage);

const [Grid, gridApi] = useVbenVxeGrid<CashBonusApi.Reward, RewardFilters>({
  formOptions: { schema: useRewardSearchFields(), submitOnChange: false },
  gridOptions: {
    columns: toGridColumns(useRewardColumns(timezoneStore.timezone)),
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        query: ({ page }: { page: PageParams }, filters: RewardFilters) =>
          query(toRewardQuery(filters), page),
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'rewardId' },
    toolbarConfig: { custom: true, refresh: true, search: true, zoom: true },
  },
});
</script>

<template>
  <Page auto-content-height>
    <Grid :table-title="title">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="cashBonusAccess.exportRewards"
          size="sm"
          variant="outline"
          :loading="exporting"
          :disabled="!canExport"
          @click="
            exportMatches(title, useRewardColumns(timezoneStore.timezone))
          "
        >
          <IconifyIcon icon="lucide:download" class="mr-2 size-4" />
          {{ $t('cash-bonus.export.button') }}
        </VbenButton>
      </template>
      <template #joinedAt="{ row }">
        {{ formatDateTime(row.joinedAt, timezoneStore.timezone) }}
      </template>
      <template #paidAt="{ row }">
        {{ formatDateTime(row.paidAt, timezoneStore.timezone) }}
      </template>
      <template #empty>
        <div class="grid justify-items-center gap-3">
          <p>
            {{
              $t(
                loadFailed
                  ? 'cash-bonus.rewards.loadFailed'
                  : 'cash-bonus.rewards.empty',
              )
            }}
          </p>
          <ElButton v-if="loadFailed" @click="gridApi.query()">
            {{ $t('page.finance.common.retry') }}
          </ElButton>
        </div>
      </template>
    </Grid>
  </Page>
</template>
