<script setup lang="ts">
import type { ECOption } from '@vben/plugins/echarts';

import type {
  StatisticsDateTimeRange,
  StatisticsRangePreset,
} from '../statistics-data';

import { computed, onMounted, ref } from 'vue';

import { Page, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { useI18n } from '@vben/locales';
import { EchartsUI, useEcharts } from '@vben/plugins/echarts';
import { getCurrentTimezone } from '@vben/utils';

import {
  ElAlert,
  ElDatePicker,
  ElMessage,
  ElOption,
  ElPopover,
  ElSelect,
} from 'element-plus';

import {
  getStatisticsOverview,
  getStatisticsRange,
  StatisticsApi,
} from '#/api';
import { $t } from '#/locales';

import {
  createDefaultStatisticsRange,
  createNgnFormatter,
  createStatisticsPresetRange,
  createStatisticsRangeQuery,
  createTodayStatisticsQuery,
  formatStatisticsBucketLabel,
  formatStatisticsDateRange,
  isStatisticsAmount,
  isStatisticsRangeAllowed,
  STATISTICS_RANGE_PRESETS,
} from '../statistics-data';

defineOptions({ name: 'StatisticsDashboard' });

interface StatisticCard {
  icon: string;
  key: string;
  primaryCurrency?: string;
  primaryLabel?: string;
  primaryValue: string;
  secondaryLabel?: string;
  secondaryValue?: string;
  title: string;
  tone: StatisticTone;
}

type StatisticTone =
  | 'amber'
  | 'blue'
  | 'cyan'
  | 'emerald'
  | 'indigo'
  | 'rose'
  | 'violet';

interface RangePresetOption {
  label: string;
  value: StatisticsRangePreset;
}

type SelectedRangePreset = 'CUSTOM' | StatisticsRangePreset;

const GRANULARITY_MESSAGE_KEYS = {
  DAY: 'page.statistics.granularity.day',
  HOUR: 'page.statistics.granularity.hour',
} as const satisfies Record<StatisticsApi.Granularity, string>;
const RANGE_PRESET_MESSAGE_KEYS = {
  LAST_7_DAYS: 'page.statistics.rangePresets.last7Days',
  LAST_14_DAYS: 'page.statistics.rangePresets.last14Days',
  LAST_24_HOURS: 'page.statistics.rangePresets.last24Hours',
  LAST_30_DAYS: 'page.statistics.rangePresets.last30Days',
  LAST_MONTH: 'page.statistics.rangePresets.lastMonth',
  THIS_MONTH: 'page.statistics.rangePresets.thisMonth',
  TODAY: 'page.statistics.rangePresets.today',
  YESTERDAY: 'page.statistics.rangePresets.yesterday',
} as const satisfies Record<StatisticsRangePreset, string>;

const now = new Date().toISOString();
const initialTimezone = getCurrentTimezone();
const initialRange = createDefaultStatisticsRange(now, initialTimezone);
const { locale } = useI18n();
const selectedRange = ref<null | StatisticsDateTimeRange>(initialRange);
const draftRange = ref<null | StatisticsDateTimeRange>([...initialRange]);
const selectedRangePreset = ref<SelectedRangePreset>('LAST_7_DAYS');
const draftRangePreset = ref<SelectedRangePreset>('LAST_7_DAYS');
const rangePopoverVisible = ref(false);
const granularity = ref<StatisticsApi.Granularity>('DAY');
const appliedGranularity = ref<StatisticsApi.Granularity>('DAY');
const overview = ref<StatisticsApi.Overview>();
const rangeResult = ref<StatisticsApi.Range>();
const overviewLoading = ref(false);
const overviewError = ref(false);
const rangeLoading = ref(false);
const rangeError = ref(false);
const moneyFormatter = computed(() => createNgnFormatter(locale.value));
const refreshLoading = computed(
  () => overviewLoading.value || rangeLoading.value,
);
const rangePresetOptions = computed<RangePresetOption[]>(() =>
  STATISTICS_RANGE_PRESETS.map((value) => ({
    label: $t(RANGE_PRESET_MESSAGE_KEYS[value]),
    value,
  })),
);
const granularityOptions = computed(() =>
  StatisticsApi.Granularities.map((value) => ({
    label: $t(GRANULARITY_MESSAGE_KEYS[value]),
    value,
  })),
);
const selectedRangeLabel = computed(() => {
  const preset = selectedRangePreset.value;
  if (preset === 'CUSTOM') {
    const range = selectedRange.value;
    return range
      ? formatStatisticsDateRange(range, locale.value)
      : $t('page.statistics.rangePresets.custom');
  }
  return (
    rangePresetOptions.value.find(({ value }) => value === preset)?.label ?? ''
  );
});
const appliedGranularityLabel = computed(() =>
  $t(GRANULARITY_MESSAGE_KEYS[appliedGranularity.value]),
);
const customerChartRef = ref<typeof EchartsUI>();
const financeChartRef = ref<typeof EchartsUI>();
const {
  getChartInstance: getCustomerChartInstance,
  renderEcharts: renderCustomerChart,
} = useEcharts(customerChartRef);
const {
  getChartInstance: getFinanceChartInstance,
  renderEcharts: renderFinanceChart,
} = useEcharts(financeChartRef);

const overviewCards = computed<StatisticCard[]>(() => {
  const data = overview.value;
  if (!data) return [];
  return [
    pairCard(
      'page.statistics.metrics.customerCount',
      data.todayNewCustomerCount,
      data.totalCustomerCount,
      'lucide:users',
      'blue',
    ),
    pairCard(
      'page.statistics.metrics.depositCustomerCount',
      data.todayDepositCustomerCount,
      data.totalDepositCustomerCount,
      'lucide:user-round-check',
      'emerald',
    ),
    singleCard(
      'page.statistics.metrics.firstDepositCustomerCount',
      data.todayFirstDepositCustomerCount,
      'page.statistics.period.today',
      'lucide:user-plus',
      'violet',
    ),
    pairCard(
      'page.statistics.metrics.invitedRegistrationCustomerCount',
      data.todayInvitedRegistrationCustomerCount,
      data.totalInvitedRegistrationCustomerCount,
      'lucide:user-round-plus',
      'cyan',
    ),
    pairCard(
      'page.statistics.metrics.invitedEverDepositedCustomerCount',
      data.todayInvitedEverDepositedCustomerCount,
      data.totalInvitedEverDepositedCustomerCount,
      'lucide:user-round-check',
      'indigo',
    ),
    pairCard(
      'page.statistics.metrics.directRegistrationCustomerCount',
      data.todayDirectRegistrationCustomerCount,
      data.totalDirectRegistrationCustomerCount,
      'lucide:contact-round',
      'cyan',
    ),
    pairCard(
      'page.statistics.metrics.directEverDepositedCustomerCount',
      data.todayDirectEverDepositedCustomerCount,
      data.totalDirectEverDepositedCustomerCount,
      'lucide:badge-check',
      'indigo',
    ),
    moneyPairCard(
      'page.statistics.metrics.depositAmount',
      data.todayDepositAmount,
      data.totalDepositAmount,
      'lucide:circle-arrow-down',
      'emerald',
    ),
    moneyPairCard(
      'page.statistics.metrics.withdrawalAmount',
      data.todayWithdrawalAmount,
      data.totalWithdrawalAmount,
      'lucide:circle-arrow-up',
      'rose',
    ),
    singleCard(
      'page.statistics.period.currentOnline',
      data.currentOnlineCustomerCount,
      undefined,
      'lucide:wifi',
      'blue',
    ),
    singleCard(
      'page.statistics.period.todayActive',
      data.todayActiveCustomerCount,
      undefined,
      'lucide:activity',
      'cyan',
    ),
    moneyPairCard(
      'page.statistics.metrics.workEarningAmount',
      data.todayWorkEarningAmount,
      data.totalWorkEarningAmount,
      'lucide:briefcase-business',
      'amber',
    ),
  ];
});

const rangeCards = computed<StatisticCard[]>(() => {
  const data = rangeResult.value?.summary;
  if (!data) return [];
  return [
    summaryCard(
      'page.statistics.metrics.invitedRegistrationCustomerCount',
      data.invitedRegistrationCustomerCount,
      'lucide:users-round',
      'cyan',
    ),
    summaryCard(
      'page.statistics.metrics.invitedEverDepositedCustomerCount',
      data.invitedEverDepositedCustomerCount,
      'lucide:user-round-check',
      'emerald',
    ),
    summaryCard(
      'page.statistics.metrics.directRegistrationCustomerCount',
      data.directRegistrationCustomerCount,
      'lucide:network',
      'amber',
    ),
    summaryCard(
      'page.statistics.metrics.directEverDepositedCustomerCount',
      data.directEverDepositedCustomerCount,
      'lucide:badge-check',
      'rose',
    ),
    summaryCard(
      'page.statistics.metrics.newCustomerCount',
      data.newCustomerCount,
      'lucide:user-plus',
      'blue',
    ),
    summaryCard(
      'page.statistics.metrics.depositCustomerCount',
      data.depositCustomerCount,
      'lucide:user-round-check',
      'emerald',
    ),
    summaryCard(
      'page.statistics.metrics.firstDepositCustomerCount',
      data.firstDepositCustomerCount,
      'lucide:sparkles',
      'violet',
    ),
    summaryCard(
      'page.statistics.metrics.depositAmount',
      money(data.depositAmount),
      'lucide:circle-arrow-down',
      'emerald',
    ),
    summaryCard(
      'page.statistics.metrics.withdrawalAmount',
      money(data.withdrawalAmount),
      'lucide:circle-arrow-up',
      'rose',
    ),
    summaryCard(
      'page.statistics.metrics.activeCustomerCount',
      data.activeCustomerCount,
      'lucide:activity',
      'indigo',
    ),
  ];
});

function pairCard(
  titleKey: string,
  primaryValue: string,
  secondaryValue: string,
  icon: string,
  tone: StatisticTone,
): StatisticCard {
  return {
    icon,
    key: titleKey,
    primaryLabel: $t('page.statistics.period.today'),
    primaryValue,
    secondaryLabel: $t('page.statistics.period.cumulative'),
    secondaryValue,
    title: $t(titleKey),
    tone,
  };
}

function moneyPairCard(
  titleKey: string,
  today: StatisticsApi.Amount,
  total: StatisticsApi.Amount,
  icon: string,
  tone: StatisticTone,
): StatisticCard {
  const primary = primaryMoneyParts(today);
  return {
    ...pairCard(titleKey, primary.value, money(total), icon, tone),
    primaryCurrency: primary.currency,
  };
}

function singleCard(
  titleKey: string,
  value: string,
  labelKey: string | undefined,
  icon: string,
  tone: StatisticTone,
): StatisticCard {
  return {
    icon,
    key: titleKey,
    primaryLabel: labelKey ? $t(labelKey) : undefined,
    primaryValue: value,
    title: $t(titleKey),
    tone,
  };
}

function summaryCard(
  titleKey: string,
  value: string,
  icon: string,
  tone: StatisticTone,
): StatisticCard {
  return {
    icon,
    key: titleKey,
    primaryValue: value,
    title: $t(titleKey),
    tone,
  };
}

function money(value: StatisticsApi.Amount): string {
  return moneyFormatter.value.format(value);
}

function primaryMoneyParts(value: StatisticsApi.Amount): {
  currency: string;
  value: string;
} {
  const parts = moneyFormatter.value.formatToParts(value);
  return {
    currency: parts.find(({ type }) => type === 'currency')?.value ?? 'NGN',
    value: parts
      .filter(({ type }) => type !== 'currency')
      .map(({ value: partValue }) => partValue)
      .join('')
      .trim(),
  };
}

function formatChartMoney(value: unknown): string {
  const amount = String(value);
  return isStatisticsAmount(amount) ? money(amount) : amount;
}

function selectRangePreset(preset: StatisticsRangePreset) {
  const range = createStatisticsPresetRange(
    preset,
    new Date().toISOString(),
    getCurrentTimezone(),
  );
  draftRange.value = [...range];
  draftRangePreset.value = preset;
}

function syncDraftRange() {
  const range = selectedRange.value;
  draftRange.value = range ? [...range] : null;
  draftRangePreset.value = selectedRangePreset.value;
}

function updateDraftRange(range: null | StatisticsDateTimeRange) {
  draftRange.value = range;
  draftRangePreset.value = 'CUSTOM';
}

async function applyRangeSelection() {
  const range = draftRange.value;
  if (!range) {
    ElMessage.warning($t('page.statistics.messages.rangeRequired'));
    return;
  }
  selectedRange.value = [...range];
  selectedRangePreset.value = draftRangePreset.value;
  rangePopoverVisible.value = false;
  await refreshStatistics();
}

async function refreshStatistics() {
  await Promise.all([loadOverview(), loadRange()]);
}

async function loadOverview() {
  overviewLoading.value = true;
  overviewError.value = false;
  try {
    const timezone = getCurrentTimezone();
    overview.value = await getStatisticsOverview(
      createTodayStatisticsQuery(new Date().toISOString(), timezone),
    );
  } catch {
    overviewError.value = true;
  } finally {
    overviewLoading.value = false;
  }
}

async function loadRange() {
  const timezone = getCurrentTimezone();
  const range = selectedRange.value;
  const requestedGranularity = granularity.value;
  if (!range) {
    ElMessage.warning($t('page.statistics.messages.rangeRequired'));
    return;
  }
  if (!isStatisticsRangeAllowed(range, requestedGranularity, timezone)) {
    ElMessage.warning(
      $t(
        requestedGranularity === 'HOUR'
          ? 'page.statistics.messages.hourRangeExceeded'
          : 'page.statistics.messages.dayRangeExceeded',
      ),
    );
    return;
  }
  rangeLoading.value = true;
  rangeError.value = false;
  try {
    const result = await getStatisticsRange(
      createStatisticsRangeQuery(range, requestedGranularity, timezone),
    );
    rangeResult.value = result;
    await renderTrends(result.points, requestedGranularity, timezone);
    appliedGranularity.value = requestedGranularity;
  } catch {
    rangeResult.value = undefined;
    clearTrends();
    rangeError.value = true;
  } finally {
    rangeLoading.value = false;
  }
}

function clearTrends() {
  getCustomerChartInstance()?.clear();
  getFinanceChartInstance()?.clear();
}

async function renderTrends(
  points: StatisticsApi.TrendPoint[],
  requestedGranularity: StatisticsApi.Granularity,
  timezone: string,
) {
  const labels = points.map(({ bucketStart }) =>
    formatStatisticsBucketLabel(
      bucketStart,
      requestedGranularity,
      locale.value,
      timezone,
    ),
  );
  const shared = {
    grid: { bottom: 16, containLabel: true, left: 36, right: 16, top: 48 },
    legend: { icon: 'circle', itemGap: 18, top: 0, type: 'scroll' as const },
    tooltip: { confine: true, trigger: 'axis' as const },
    xAxis: {
      axisLabel: { hideOverlap: true, rotate: 35 },
      axisLine: { show: false },
      axisTick: { show: false },
      boundaryGap: false,
      data: labels,
      type: 'category' as const,
    },
    yAxis: {
      axisLine: { show: false },
      axisTick: { show: false },
      minInterval: 1,
      splitLine: { lineStyle: { type: 'dashed' as const } },
      type: 'value' as const,
    },
  };
  const customerOptions: ECOption = {
    ...shared,
    color: [
      '#3b82f6',
      '#10b981',
      '#8b5cf6',
      '#06b6d4',
      '#f59e0b',
      '#f43f5e',
      '#6366f1',
      '#84cc16',
    ],
    series: [
      lineSeries(
        'page.statistics.metrics.newCustomerCount',
        points,
        'newCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.depositCustomerCount',
        points,
        'depositCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.firstDepositCustomerCount',
        points,
        'firstDepositCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.activeCustomerCount',
        points,
        'activeCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.invitedRegistrationCustomerCount',
        points,
        'invitedRegistrationCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.invitedEverDepositedCustomerCount',
        points,
        'invitedEverDepositedCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.directRegistrationCustomerCount',
        points,
        'directRegistrationCustomerCount',
      ),
      lineSeries(
        'page.statistics.metrics.directEverDepositedCustomerCount',
        points,
        'directEverDepositedCustomerCount',
      ),
    ],
  };
  const financeOptions: ECOption = {
    ...shared,
    color: ['#10b981', '#f43f5e'],
    series: [
      lineSeries(
        'page.statistics.metrics.depositAmount',
        points,
        'depositAmount',
        0.08,
      ),
      lineSeries(
        'page.statistics.metrics.withdrawalAmount',
        points,
        'withdrawalAmount',
        0.08,
      ),
    ],
    tooltip: {
      confine: true,
      trigger: 'axis',
      valueFormatter: formatChartMoney,
    },
    yAxis: {
      axisLabel: { formatter: formatChartMoney },
      axisLine: { show: false },
      axisTick: { show: false },
      splitLine: { lineStyle: { type: 'dashed' } },
      type: 'value',
    },
  };
  await Promise.all([
    renderCustomerChart(customerOptions),
    renderFinanceChart(financeOptions),
  ]);
}

function lineSeries(
  nameKey: string,
  points: StatisticsApi.TrendPoint[],
  field: keyof StatisticsApi.RangeSummary,
  areaOpacity = 0,
) {
  return {
    ...(areaOpacity > 0 ? { areaStyle: { opacity: areaOpacity } } : {}),
    data: points.map((point) => point[field]),
    emphasis: { focus: 'series' as const },
    lineStyle: { width: 3 },
    name: $t(nameKey),
    showSymbol: false,
    smooth: true,
    symbolSize: 7,
    type: 'line' as const,
  };
}

onMounted(() => {
  void refreshStatistics();
});
</script>

<template>
  <Page auto-content-height>
    <div class="statistics-dashboard">
      <ElAlert
        v-if="overviewError"
        class="statistics-dashboard__alert"
        :closable="false"
        show-icon
        :title="$t('page.statistics.messages.loadFailed')"
        type="error"
      />
      <section
        class="statistics-dashboard__metrics"
        :aria-busy="overviewLoading"
        :aria-label="$t('page.statistics.overview.title')"
      >
        <article
          v-for="card in overviewCards"
          :key="card.key"
          class="statistics-dashboard__metric-card"
          :class="`statistics-dashboard__metric-card--${card.tone}`"
        >
          <div class="statistics-dashboard__metric-icon" aria-hidden="true">
            <IconifyIcon :icon="card.icon" />
          </div>
          <div class="statistics-dashboard__metric-content">
            <div class="statistics-dashboard__metric-heading">
              <h2 class="statistics-dashboard__metric-title">
                {{ card.title }}
              </h2>
              <span
                v-if="card.primaryLabel"
                class="statistics-dashboard__metric-period"
              >
                {{ card.primaryLabel }}
              </span>
            </div>
            <strong class="statistics-dashboard__metric-value">
              <span
                v-if="card.primaryCurrency"
                class="statistics-dashboard__metric-currency"
              >
                {{ card.primaryCurrency }}
              </span>
              <span class="statistics-dashboard__metric-value-number">
                {{ card.primaryValue }}
              </span>
            </strong>
            <p
              v-if="card.secondaryLabel"
              class="statistics-dashboard__metric-secondary"
            >
              <span>{{ card.secondaryLabel }}</span>
              <strong>{{ card.secondaryValue }}</strong>
            </p>
          </div>
        </article>
        <article
          v-for="placeholderIndex in overviewLoading && !overview ? 12 : 0"
          :key="`overview-loading-${placeholderIndex}`"
          aria-hidden="true"
          class="statistics-dashboard__metric-card statistics-dashboard__metric-card--loading"
        >
          <div
            class="statistics-dashboard__metric-icon statistics-dashboard__skeleton"
          ></div>
          <div class="statistics-dashboard__metric-content">
            <span
              class="statistics-dashboard__skeleton statistics-dashboard__skeleton--metric-title"
            ></span>
            <span
              class="statistics-dashboard__skeleton statistics-dashboard__skeleton--metric-value"
            ></span>
            <span
              class="statistics-dashboard__skeleton statistics-dashboard__skeleton--metric-secondary"
            ></span>
          </div>
        </article>
      </section>

      <section
        class="statistics-dashboard__query-panel"
        :aria-busy="rangeLoading"
        :aria-label="$t('page.statistics.range.dateTimeRange')"
      >
        <div class="statistics-dashboard__filter-bar">
          <div class="statistics-dashboard__filter-primary">
            <span class="statistics-dashboard__filter-label">
              {{ $t('page.statistics.range.dateTimeRange') }}:
            </span>
            <ElPopover
              v-model:visible="rangePopoverVisible"
              placement="bottom-start"
              trigger="click"
              width="min(34rem, calc(100vw - 2rem))"
              @show="syncDraftRange"
            >
              <template #reference>
                <button
                  class="statistics-dashboard__range-trigger"
                  type="button"
                >
                  <IconifyIcon
                    class="statistics-dashboard__range-trigger-icon"
                    aria-hidden="true"
                    icon="lucide:calendar-range"
                  />
                  <span class="statistics-dashboard__range-trigger-label">
                    {{ selectedRangeLabel }}
                  </span>
                  <IconifyIcon
                    class="statistics-dashboard__range-trigger-chevron"
                    :class="{
                      'statistics-dashboard__range-trigger-chevron--open':
                        rangePopoverVisible,
                    }"
                    aria-hidden="true"
                    icon="lucide:chevron-down"
                  />
                </button>
              </template>

              <div class="statistics-dashboard__range-popover">
                <div class="statistics-dashboard__preset-grid">
                  <button
                    v-for="option in rangePresetOptions"
                    :key="option.value"
                    class="statistics-dashboard__preset-button"
                    :class="{
                      'statistics-dashboard__preset-button--active':
                        draftRangePreset === option.value,
                    }"
                    :data-preset="option.value"
                    type="button"
                    @click="selectRangePreset(option.value)"
                  >
                    {{ option.label }}
                  </button>
                </div>
                <div class="statistics-dashboard__custom-range">
                  <div class="statistics-dashboard__custom-range-labels">
                    <label for="statistics-range-start">
                      {{ $t('page.statistics.range.startDate') }}
                    </label>
                    <label for="statistics-range-end">
                      {{ $t('page.statistics.range.endDate') }}
                    </label>
                  </div>
                  <ElDatePicker
                    class="statistics-dashboard__custom-range-picker"
                    :clearable="false"
                    :end-placeholder="$t('page.statistics.range.endDate')"
                    :id="['statistics-range-start', 'statistics-range-end']"
                    :model-value="draftRange"
                    :start-placeholder="$t('page.statistics.range.startDate')"
                    type="datetimerange"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    @update:model-value="updateDraftRange"
                  />
                  <div class="statistics-dashboard__custom-range-actions">
                    <VbenButton
                      class="statistics-dashboard__range-apply"
                      @click="applyRangeSelection"
                    >
                      {{ $t('page.statistics.actions.apply') }}
                    </VbenButton>
                  </div>
                </div>
              </div>
            </ElPopover>
            <VbenButton
              class="statistics-dashboard__refresh-button shadow-none"
              :loading="refreshLoading"
              variant="outline"
              @click="refreshStatistics"
            >
              <IconifyIcon aria-hidden="true" icon="lucide:refresh-cw" />
              {{ $t('page.statistics.actions.refresh') }}
            </VbenButton>
          </div>
          <div class="statistics-dashboard__granularity-filter">
            <span class="statistics-dashboard__filter-label">
              {{ $t('page.statistics.granularity.title') }}:
            </span>
            <ElSelect
              v-model="granularity"
              class="statistics-dashboard__granularity-select"
              :aria-label="$t('page.statistics.granularity.title')"
            >
              <ElOption
                v-for="option in granularityOptions"
                :key="option.value"
                :label="option.label"
                :value="option.value"
              />
            </ElSelect>
          </div>
        </div>

        <ElAlert
          v-if="rangeError"
          class="statistics-dashboard__alert"
          :closable="false"
          show-icon
          :title="$t('page.statistics.messages.loadFailed')"
          type="error"
        />

        <div class="statistics-dashboard__range-grid">
          <article
            v-for="card in rangeCards"
            :key="card.key"
            class="statistics-dashboard__range-card"
            :class="`statistics-dashboard__range-card--${card.tone}`"
          >
            <div class="statistics-dashboard__range-icon" aria-hidden="true">
              <IconifyIcon :icon="card.icon" />
            </div>
            <div class="statistics-dashboard__range-content">
              <h2 class="statistics-dashboard__range-title">
                {{ card.title }}
              </h2>
              <strong class="statistics-dashboard__range-value">
                {{ card.primaryValue }}
              </strong>
            </div>
          </article>
          <article
            v-for="placeholderIndex in rangeLoading && !rangeResult ? 10 : 0"
            :key="`range-loading-${placeholderIndex}`"
            aria-hidden="true"
            class="statistics-dashboard__range-card statistics-dashboard__range-card--loading"
          >
            <div
              class="statistics-dashboard__range-icon statistics-dashboard__skeleton"
            ></div>
            <div class="statistics-dashboard__range-content">
              <span
                class="statistics-dashboard__skeleton statistics-dashboard__skeleton--range-title"
              ></span>
              <span
                class="statistics-dashboard__skeleton statistics-dashboard__skeleton--range-value"
              ></span>
            </div>
          </article>
        </div>
      </section>

      <section class="statistics-dashboard__charts">
        <article class="statistics-dashboard__chart-card">
          <header class="statistics-dashboard__chart-header">
            <div class="statistics-dashboard__chart-heading">
              <span
                class="statistics-dashboard__chart-icon statistics-dashboard__chart-icon--customer"
                aria-hidden="true"
              >
                <IconifyIcon icon="lucide:users-round" />
              </span>
              <h2 class="statistics-dashboard__chart-title">
                {{ $t('page.statistics.trend.customerTitle') }}
              </h2>
            </div>
            <span class="statistics-dashboard__chart-granularity">
              {{ appliedGranularityLabel }}
            </span>
          </header>
          <EchartsUI
            ref="customerChartRef"
            height="clamp(280px, 32vw, 360px)"
          />
        </article>
        <article class="statistics-dashboard__chart-card">
          <header class="statistics-dashboard__chart-header">
            <div class="statistics-dashboard__chart-heading">
              <span
                class="statistics-dashboard__chart-icon statistics-dashboard__chart-icon--finance"
                aria-hidden="true"
              >
                <IconifyIcon icon="lucide:chart-no-axes-combined" />
              </span>
              <h2 class="statistics-dashboard__chart-title">
                {{ $t('page.statistics.trend.financeTitle') }}
              </h2>
            </div>
            <span class="statistics-dashboard__chart-granularity">
              {{ appliedGranularityLabel }}
            </span>
          </header>
          <EchartsUI ref="financeChartRef" height="clamp(280px, 32vw, 360px)" />
        </article>
      </section>
    </div>
  </Page>
</template>

<style scoped>
.statistics-dashboard {
  --statistics-dashboard-radius: calc(var(--radius) * 1.75);
  --statistics-dashboard-inner-radius: max(
    0px,
    calc(var(--statistics-dashboard-radius) - 2px)
  );

  display: grid;
  gap: 1.25rem;
  align-content: start;
  min-width: 0;
  min-height: 100%;
  background:
    radial-gradient(
      circle at 8% 4%,
      hsl(var(--primary) / 8%),
      transparent 30rem
    ),
    hsl(var(--background-deep));
}

.statistics-dashboard__metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.75rem;
}

.statistics-dashboard__metric-card,
.statistics-dashboard__query-panel,
.statistics-dashboard__chart-card {
  background: hsl(var(--card));
  border: 1px solid hsl(var(--border) / 78%);
  box-shadow:
    0 1px 2px rgb(15 23 42 / 4%),
    0 10px 30px rgb(15 23 42 / 5%);
}

.statistics-dashboard__metric-card {
  --statistics-dashboard-tone: #3b82f6;

  position: relative;
  display: grid;
  grid-template-columns: 2rem minmax(0, 1fr);
  gap: 0.625rem;
  min-width: 0;
  min-height: 6.25rem;
  padding: 0.625rem 0.75rem;
  overflow: hidden;
  border-radius: var(--statistics-dashboard-radius);
  transition:
    border-color 160ms ease,
    box-shadow 160ms ease,
    transform 160ms ease;
}

.statistics-dashboard__metric-card::after {
  position: absolute;
  top: -2rem;
  right: -2rem;
  width: 5rem;
  height: 5rem;
  pointer-events: none;
  content: '';
  background: color-mix(
    in srgb,
    var(--statistics-dashboard-tone) 9%,
    transparent
  );
  border-radius: 999px;
}

.statistics-dashboard__metric-card:hover {
  border-color: color-mix(
    in srgb,
    var(--statistics-dashboard-tone) 28%,
    hsl(var(--border))
  );
  box-shadow:
    0 2px 5px rgb(15 23 42 / 5%),
    0 14px 34px rgb(15 23 42 / 8%);
  transform: translateY(-2px);
}

.statistics-dashboard__metric-card--loading:hover {
  border-color: hsl(var(--border) / 78%);
  box-shadow:
    0 1px 2px rgb(15 23 42 / 4%),
    0 10px 30px rgb(15 23 42 / 5%);
  transform: none;
}

.statistics-dashboard__metric-card--blue,
.statistics-dashboard__range-card--blue {
  --statistics-dashboard-tone: #3b82f6;
}

.statistics-dashboard__metric-card--cyan,
.statistics-dashboard__range-card--cyan {
  --statistics-dashboard-tone: #06b6d4;
}

.statistics-dashboard__metric-card--emerald,
.statistics-dashboard__range-card--emerald {
  --statistics-dashboard-tone: #10b981;
}

.statistics-dashboard__metric-card--violet,
.statistics-dashboard__range-card--violet {
  --statistics-dashboard-tone: #8b5cf6;
}

.statistics-dashboard__metric-card--rose,
.statistics-dashboard__range-card--rose {
  --statistics-dashboard-tone: #f43f5e;
}

.statistics-dashboard__metric-card--amber,
.statistics-dashboard__range-card--amber {
  --statistics-dashboard-tone: #f59e0b;
}

.statistics-dashboard__metric-card--indigo,
.statistics-dashboard__range-card--indigo {
  --statistics-dashboard-tone: #6366f1;
}

.statistics-dashboard__metric-icon,
.statistics-dashboard__range-icon,
.statistics-dashboard__chart-icon {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  color: var(--statistics-dashboard-tone);
  background: color-mix(
    in srgb,
    var(--statistics-dashboard-tone) 13%,
    transparent
  );
}

.statistics-dashboard__metric-icon {
  width: 2rem;
  height: 2rem;
  font-size: 1rem;
  border-radius: var(--statistics-dashboard-inner-radius);
}

.statistics-dashboard__metric-content {
  z-index: 1;
  min-width: 0;
}

.statistics-dashboard__skeleton {
  position: relative;
  display: block;
  overflow: hidden;
  background: hsl(var(--muted));
}

.statistics-dashboard__skeleton::after {
  position: absolute;
  inset: 0;
  content: '';
  background: linear-gradient(
    90deg,
    transparent,
    hsl(var(--card) / 72%),
    transparent
  );
  transform: translateX(-100%);
  animation: statistics-dashboard-skeleton 1.4s ease-in-out infinite;
}

.statistics-dashboard__skeleton--metric-title {
  width: 58%;
  height: 0.75rem;
  margin-top: 0.125rem;
  border-radius: 999px;
}

.statistics-dashboard__skeleton--metric-value {
  width: 72%;
  height: 1.75rem;
  margin-top: 0.5rem;
  border-radius: 999px;
}

.statistics-dashboard__skeleton--metric-secondary {
  width: 48%;
  height: 0.75rem;
  margin-top: 0.5rem;
  border-radius: 999px;
}

.statistics-dashboard__metric-heading {
  display: flex;
  gap: 0.5rem;
  align-items: center;
  justify-content: space-between;
  min-width: 0;
}

.statistics-dashboard__metric-title,
.statistics-dashboard__range-title {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  font-weight: 600;
  color: hsl(var(--muted-foreground));
}

.statistics-dashboard__metric-title {
  font-size: 0.8125rem;
  line-height: 1.25rem;
  overflow-wrap: anywhere;
}

.statistics-dashboard__range-title {
  font-size: 0.8125rem;
  line-height: 1.25rem;
  white-space: nowrap;
}

.statistics-dashboard__metric-period,
.statistics-dashboard__chart-granularity {
  flex: none;
  font-weight: 600;
  color: var(--statistics-dashboard-tone);
  background: color-mix(
    in srgb,
    var(--statistics-dashboard-tone) 9%,
    transparent
  );
  border-radius: 999px;
}

.statistics-dashboard__metric-period {
  padding: 0.0625rem 0.375rem;
  font-size: 0.6875rem;
  line-height: 1rem;
}

.statistics-dashboard__metric-value {
  display: flex;
  gap: 0.3em;
  align-items: baseline;
  max-width: 100%;
  margin-top: 0.125rem;
  overflow: hidden;
  font-size: clamp(1.25rem, 1.6vw, 1.75rem);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1;
  color: hsl(var(--card-foreground));
  letter-spacing: -0.035em;
  white-space: nowrap;
}

.statistics-dashboard__metric-currency {
  flex: none;
  font-size: 0.625em;
  font-weight: 600;
  line-height: 1;
  letter-spacing: 0;
}

.statistics-dashboard__metric-value-number {
  min-width: 0;
  padding-right: 0.08em;
  overflow: hidden;
  text-overflow: ellipsis;
  line-height: 1;
}

.statistics-dashboard__metric-secondary {
  display: flex;
  gap: 0.375rem;
  align-items: baseline;
  margin-top: 0.25rem;
  font-size: 0.75rem;
  line-height: 1.25rem;
  color: hsl(var(--muted-foreground));
}

.statistics-dashboard__metric-secondary strong {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 0.875rem;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--statistics-dashboard-tone);
  white-space: nowrap;
}

.statistics-dashboard__query-panel,
.statistics-dashboard__chart-card {
  min-width: 0;
  border-radius: var(--statistics-dashboard-radius);
}

.statistics-dashboard__query-panel {
  padding: 1rem;
}

.statistics-dashboard__filter-bar,
.statistics-dashboard__filter-primary,
.statistics-dashboard__granularity-filter {
  display: flex;
  align-items: center;
}

.statistics-dashboard__filter-bar {
  gap: 1rem;
  justify-content: space-between;
}

.statistics-dashboard__filter-primary,
.statistics-dashboard__granularity-filter {
  gap: 0.75rem;
  min-width: 0;
}

.statistics-dashboard__filter-label {
  flex: none;
  font-size: 0.875rem;
  font-weight: 600;
  color: hsl(var(--card-foreground));
}

.statistics-dashboard__range-trigger {
  display: inline-flex;
  gap: 0.625rem;
  align-items: center;
  max-width: 18rem;
  height: 2.5rem;
  padding: 0 0.875rem;
  color: hsl(var(--card-foreground));
  cursor: pointer;
  background: hsl(var(--card));
  border: 1px solid hsl(var(--border));
  border-radius: var(--statistics-dashboard-radius);
  transition:
    color 160ms ease,
    border-color 160ms ease,
    box-shadow 160ms ease;
}

.statistics-dashboard__range-trigger:hover,
.statistics-dashboard__range-trigger:focus-visible {
  color: hsl(var(--primary));
  border-color: hsl(var(--primary) / 68%);
}

.statistics-dashboard__range-trigger:focus-visible {
  outline: none;
  box-shadow: 0 0 0 3px hsl(var(--primary) / 14%);
}

.statistics-dashboard__range-trigger-icon,
.statistics-dashboard__range-trigger-chevron {
  flex: none;
  font-size: 1rem;
  color: hsl(var(--muted-foreground));
}

.statistics-dashboard__range-trigger-label {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  font-weight: 600;
  white-space: nowrap;
}

.statistics-dashboard__range-trigger-chevron {
  transition: transform 160ms ease;
}

.statistics-dashboard__range-trigger-chevron--open {
  transform: rotate(180deg);
}

.statistics-dashboard__refresh-button {
  gap: 0.375rem;
  height: 2.5rem;
}

.statistics-dashboard__granularity-select {
  width: 7.5rem;
}

.statistics-dashboard__range-popover {
  display: grid;
  gap: 1rem;
}

.statistics-dashboard__preset-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.375rem 0.75rem;
}

.statistics-dashboard__preset-button {
  min-width: 0;
  padding: 0.625rem 0.75rem;
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 0.875rem;
  font-weight: 500;
  color: hsl(var(--muted-foreground));
  text-align: center;
  white-space: nowrap;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: var(--statistics-dashboard-inner-radius);
  transition:
    color 160ms ease,
    background-color 160ms ease;
}

.statistics-dashboard__preset-button:hover,
.statistics-dashboard__preset-button:focus-visible {
  color: hsl(var(--card-foreground));
  outline: none;
  background: hsl(var(--muted));
}

.statistics-dashboard__preset-button--active,
.statistics-dashboard__preset-button--active:hover {
  color: hsl(var(--primary));
  background: hsl(var(--primary) / 13%);
}

.statistics-dashboard__custom-range {
  display: grid;
  gap: 0.625rem;
  padding-top: 1rem;
  border-top: 1px solid hsl(var(--border) / 72%);
}

.statistics-dashboard__custom-range-labels {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2.25rem;
  padding: 0 0.25rem;
  font-size: 0.75rem;
  font-weight: 600;
  color: hsl(var(--muted-foreground));
}

.statistics-dashboard__custom-range-labels label:last-child {
  text-align: left;
}

.statistics-dashboard__custom-range-picker {
  width: 100% !important;
}

.statistics-dashboard__custom-range-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 0.25rem;
}

.statistics-dashboard__range-apply {
  min-width: 5.25rem;
}

.statistics-dashboard__alert {
  margin-top: 1rem;
}

.statistics-dashboard__range-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 0.75rem;
  padding-top: 1rem;
  margin-top: 1rem;
  border-top: 1px solid hsl(var(--border) / 72%);
}

.statistics-dashboard__range-card {
  --statistics-dashboard-tone: #3b82f6;

  display: grid;
  grid-template-columns: 2.25rem minmax(0, 1fr);
  gap: 0.625rem;
  align-items: center;
  min-width: 0;
  padding: 0.75rem;
  background: color-mix(
    in srgb,
    var(--statistics-dashboard-tone) 5%,
    hsl(var(--card))
  );
  border: 1px solid
    color-mix(in srgb, var(--statistics-dashboard-tone) 14%, hsl(var(--border)));
  border-radius: var(--statistics-dashboard-radius);
}

.statistics-dashboard__skeleton--range-title {
  width: 68%;
  height: 0.625rem;
  border-radius: 999px;
}

.statistics-dashboard__skeleton--range-value {
  width: 52%;
  height: 1rem;
  margin-top: 0.5rem;
  border-radius: 999px;
}

.statistics-dashboard__range-icon {
  width: 2.25rem;
  height: 2.25rem;
  font-size: 1rem;
  border-radius: var(--statistics-dashboard-inner-radius);
}

.statistics-dashboard__range-content {
  min-width: 0;
}

.statistics-dashboard__range-value {
  display: block;
  margin-top: 0.125rem;
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 1rem;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1.4;
  color: hsl(var(--card-foreground));
  white-space: nowrap;
}

.statistics-dashboard__charts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1rem;
}

.statistics-dashboard__chart-card {
  padding: 1rem 1rem 0.5rem;
}

.statistics-dashboard__chart-header,
.statistics-dashboard__chart-heading {
  display: flex;
  align-items: center;
}

.statistics-dashboard__chart-header {
  gap: 1rem;
  justify-content: space-between;
  padding: 0 0.25rem 0.75rem;
}

.statistics-dashboard__chart-heading {
  gap: 0.625rem;
  min-width: 0;
}

.statistics-dashboard__chart-icon {
  width: 2rem;
  height: 2rem;
  font-size: 0.9375rem;
  border-radius: var(--statistics-dashboard-inner-radius);
}

.statistics-dashboard__chart-icon--customer {
  --statistics-dashboard-tone: #3b82f6;
}

.statistics-dashboard__chart-icon--finance {
  --statistics-dashboard-tone: #10b981;
}

.statistics-dashboard__chart-title {
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 1rem;
  font-weight: 700;
  line-height: 1.5rem;
  color: hsl(var(--card-foreground));
  white-space: nowrap;
}

.statistics-dashboard__chart-granularity {
  --statistics-dashboard-tone: #64748b;

  padding: 0.125rem 0.45rem;
  font-size: 0.6875rem;
  line-height: 1rem;
}

@media (max-width: 1199px) {
  .statistics-dashboard__range-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1199px) {
  .statistics-dashboard__metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .statistics-dashboard__charts {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 767px) {
  .statistics-dashboard {
    gap: 0.875rem;
  }

  .statistics-dashboard__filter-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .statistics-dashboard__filter-primary,
  .statistics-dashboard__granularity-filter {
    width: 100%;
  }

  .statistics-dashboard__granularity-filter {
    justify-content: flex-end;
  }

  .statistics-dashboard__range-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 575px) {
  .statistics-dashboard__metrics,
  .statistics-dashboard__range-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .statistics-dashboard__metric-card:hover {
    transform: none;
  }

  .statistics-dashboard__filter-primary {
    flex-wrap: wrap;
  }

  .statistics-dashboard__filter-primary > .statistics-dashboard__filter-label {
    width: 100%;
  }

  .statistics-dashboard__range-trigger {
    flex: 1;
    max-width: none;
  }

  .statistics-dashboard__granularity-filter {
    justify-content: space-between;
  }
}

@media (prefers-reduced-motion: reduce) {
  .statistics-dashboard__metric-card {
    transition: none;
  }

  .statistics-dashboard__skeleton::after {
    animation: none;
  }
}

@keyframes statistics-dashboard-skeleton {
  100% {
    transform: translateX(100%);
  }
}
</style>
