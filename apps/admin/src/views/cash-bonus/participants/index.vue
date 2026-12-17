<script setup lang="ts">
import type { ParticipantFilters } from './data';

import type { CashBonusApi, PageParams } from '#/api';

import { computed, ref, watch } from 'vue';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { useTimezoneStore } from '@vben/stores';
import { formatDateTime } from '@vben/utils';

import { ElAlert, ElButton, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  getCashBonusParticipantsExportPage,
  getCashBonusParticipantsPage,
  getCashBonusStatistics,
} from '#/api';
import { $t } from '#/locales';

import {
  cashBonusAccess,
  formatCashBonusAmount,
  formatCashBonusCount,
  formatCashBonusStatus,
} from '../presentation';
import { toGridColumns, useCashBonusRecords } from '../records';
import {
  friendCountTitle,
  toParticipantQuery,
  useParticipantColumns,
  useParticipantSearchFields,
} from './data';
import ParticipantDetail from './detail.vue';

defineOptions({ name: 'CashBonusParticipants' });

const { hasAccessByCodes } = useAccess();
const timezoneStore = useTimezoneStore();
const canDetail = hasAccessByCodes([cashBonusAccess.participantDetail]);
const [DetailDrawer, detailDrawer] = useVbenDrawer({
  connectedComponent: ParticipantDetail,
  destroyOnClose: true,
});
const {
  canExport,
  exporting,
  exportMatches,
  firstRow,
  hasFilters,
  loadFailed,
  query,
} = useCashBonusRecords(
  getCashBonusParticipantsPage,
  getCashBonusParticipantsExportPage,
);
const statistics = ref<CashBonusApi.Statistics>();
const statisticsFailed = ref(false);
let statisticsRequest = 0;
const title = computed(() => $t('cash-bonus.participants.title'));

const metrics = [
  'participantCount',
  'todayParticipantCount',
  'readyCount',
  'paidCount',
  'totalPaidAmount',
  'todayPaidAmount',
] as const;

const [Grid, gridApi] = useVbenVxeGrid<
  CashBonusApi.Participant,
  ParticipantFilters
>({
  formOptions: { schema: useParticipantSearchFields(), submitOnChange: false },
  gridOptions: {
    columns: [
      ...toGridColumns(useParticipantColumns(timezoneStore.timezone)),
      ...(canDetail
        ? [
            {
              fixed: 'right' as const,
              slots: { default: 'actions' },
              title: $t('cash-bonus.fields.actions'),
              width: 130,
            },
          ]
        : []),
    ],
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        query: ({ page }: { page: PageParams }, filters: ParticipantFilters) =>
          query(toParticipantQuery(filters), page),
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'customerId' },
    toolbarConfig: {
      custom: true,
      refresh: { queryMethod: refresh },
      search: true,
      zoom: true,
    },
  },
});

function showDetail(row: CashBonusApi.Participant) {
  if (canDetail) detailDrawer.setData({ customerId: row.customerId }).open();
}

async function loadStatistics() {
  const request = ++statisticsRequest;
  statistics.value = undefined;
  statisticsFailed.value = false;
  try {
    const result = await getCashBonusStatistics(timezoneStore.timezone);
    if (request === statisticsRequest) statistics.value = result;
  } catch {
    if (request === statisticsRequest) statisticsFailed.value = true;
  }
}

async function refresh() {
  await Promise.all([gridApi.query(), loadStatistics()]);
}

function formatMetric(value: number | string | undefined) {
  if (value === undefined) return '—';
  return typeof value === 'number'
    ? formatCashBonusCount(value)
    : formatCashBonusAmount(value);
}

async function resetFilters() {
  await gridApi.formApi.reset();
  gridApi.formApi.setLatestSubmissionValues({});
  await gridApi.reload();
}

watch(() => timezoneStore.timezone, loadStatistics, { immediate: true });
</script>

<template>
  <Page auto-content-height>
    <DetailDrawer />
    <div class="cash-bonus-participants">
      <ElAlert
        v-if="statisticsFailed"
        :title="$t('cash-bonus.participants.statisticsFailed')"
        :closable="false"
        show-icon
        type="error"
      >
        <ElButton @click="loadStatistics">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <dl
        v-else
        class="cash-bonus-participants__statistics"
        :aria-label="$t('cash-bonus.statistics.title')"
      >
        <div
          v-for="metric in metrics"
          :key="metric"
          class="cash-bonus-participants__metric"
        >
          <dt>{{ $t(`cash-bonus.statistics.${metric}`) }}</dt>
          <dd>{{ formatMetric(statistics?.[metric]) }}</dd>
        </div>
      </dl>

      <Grid class="cash-bonus-participants__grid" :table-title="title">
        <template #toolbar-tools>
          <VbenButton
            v-access:code="cashBonusAccess.exportParticipants"
            size="sm"
            variant="outline"
            :loading="exporting"
            :disabled="!canExport"
            @click="
              exportMatches(
                title,
                useParticipantColumns(timezoneStore.timezone, firstRow),
              )
            "
          >
            <IconifyIcon icon="lucide:download" class="mr-2 size-4" />
            {{ $t('cash-bonus.export.button') }}
          </VbenButton>
        </template>
        <template #invitationHeader>
          {{ friendCountTitle('invitation', firstRow?.inviteVipLevel) }}
        </template>
        <template #finalHeader>
          {{ friendCountTitle('final', firstRow?.finalVipLevel) }}
        </template>
        <template #joinedAt="{ row }">
          {{ formatDateTime(row.joinedAt, timezoneStore.timezone) }}
        </template>
        <template #status="{ row }">
          <ElTag
            effect="plain"
            :type="
              row.status === 'PAID'
                ? 'success'
                : row.status === 'READY'
                  ? 'warning'
                  : 'info'
            "
          >
            {{ formatCashBonusStatus(row.status) }}
          </ElTag>
        </template>
        <template #actions="{ row }">
          <VbenTableAction
            :actions="[
              {
                auth: cashBonusAccess.participantDetail,
                text: $t('cash-bonus.participants.viewDetail'),
                onClick: () => showDetail(row),
              },
            ]"
          />
        </template>
        <template #empty>
          <div class="cash-bonus-participants__empty">
            <p>
              {{
                $t(
                  loadFailed
                    ? 'cash-bonus.participants.loadFailed'
                    : 'cash-bonus.participants.empty',
                )
              }}
            </p>
            <ElButton v-if="loadFailed" @click="gridApi.query()">
              {{ $t('page.finance.common.retry') }}
            </ElButton>
            <ElButton v-else-if="hasFilters" @click="resetFilters">
              {{ $t('cash-bonus.participants.resetFilters') }}
            </ElButton>
          </div>
        </template>
      </Grid>
    </div>
  </Page>
</template>

<style scoped>
.cash-bonus-participants {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  height: 100%;
}

.cash-bonus-participants__statistics {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 9.25rem), 1fr));
  gap: 0.75rem;
}

.cash-bonus-participants__metric {
  min-width: 0;
  padding: 0.75rem;
  font-size: 0.8125rem;
  color: var(--el-text-color-secondary);
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-light);
  border-radius: 0.5rem;
}

.cash-bonus-participants__metric dd {
  margin: 0.25rem 0 0;
  font-size: 1.1rem;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-primary);
  overflow-wrap: anywhere;
}

.cash-bonus-participants__grid {
  flex: 1;
  min-height: 22rem;
}

.cash-bonus-participants__empty {
  display: grid;
  gap: 0.75rem;
  justify-items: center;
}
</style>
