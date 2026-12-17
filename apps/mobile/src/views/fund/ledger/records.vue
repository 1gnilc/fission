<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import { formatDateTime } from '@vben/utils';

import {
  continueDeposit,
  FinanceApi,
  getCustomerLedgerPage,
  getDeposit,
  getDepositPage,
  getWithdrawal,
  getWithdrawalPage,
} from '#/api/core';
import EmptyState from '#/components/empty-state/index.vue';
import { formatNairaString, formatWholeNairaString } from '#/utils/money';

import {
  depositStatusMessageKeys,
  financeRecordDetailMessageKeys,
  ledgerTypeMessageKeys,
  withdrawalStatusMessageKeys,
} from '../message-keys';

type FinanceRecordKind = 'deposit' | 'ledger' | 'withdrawal';
const props = withDefaults(
  defineProps<{
    embedded?: boolean;
    kind?: FinanceRecordKind;
  }>(),
  {
    kind: 'ledger',
  },
);
const WITHDRAWAL_RECORD_TAB_IDS = [
  'PROCESSING',
  'REJECTED',
  'PAID',
  'TRANSFER_FAILED',
] as const;
type WithdrawalRecordTabId = (typeof WITHDRAWAL_RECORD_TAB_IDS)[number];
type RecordTabId =
  | 'ALL'
  | 'CASH_BONUS'
  | FinanceApi.DepositStatus
  | WithdrawalRecordTabId;

const withdrawalStatusFilters = {
  PAID: ['PAID'],
  PROCESSING: [
    'PENDING',
    'APPROVED',
    'TRANSFER_INITIATING',
    'TRANSFERRING',
    'TRANSFER_RETRY_PENDING',
  ],
  REJECTED: ['REJECTED'],
  TRANSFER_FAILED: ['TRANSFER_FAILED'],
} as const satisfies Record<
  WithdrawalRecordTabId,
  readonly FinanceApi.WithdrawalStatus[]
>;
const withdrawalRecordTabMessageKeys = {
  PAID: 'ledger.statuses.PAID',
  PROCESSING: 'ledger.statusGroups.processing',
  REJECTED: 'ledger.statuses.REJECTED',
  TRANSFER_FAILED: 'ledger.statuses.TRANSFER_FAILED',
} as const satisfies Record<WithdrawalRecordTabId, string>;

function isWithdrawalRecordTabId(
  tabId: RecordTabId,
): tabId is WithdrawalRecordTabId {
  return (
    tabId === 'PROCESSING' ||
    tabId === 'REJECTED' ||
    tabId === 'PAID' ||
    tabId === 'TRANSFER_FAILED'
  );
}

interface DisplayRecord {
  amount: string;
  createdAt: string;
  createdAtLabel: string;
  detail: string;
  detailKey: string;
  direction: 'expense' | 'income';
  key: string;
  paidAmount?: string;
  resourceId?: string;
  status?: FinanceApi.DepositStatus | FinanceApi.WithdrawalStatus;
  typeKey: string;
  wholeAmount?: boolean;
}

interface RecordTab {
  emptyKey: string;
  id: RecordTabId;
  labelKey: string;
}

interface RecordTabState {
  error: boolean;
  finished: boolean;
  loading: boolean;
  nextPage: number;
  pending: boolean;
  records: DisplayRecord[];
  refreshing: boolean;
}

const PAGE_SIZE = 10;
function createTabState(): RecordTabState {
  return {
    error: false,
    finished: false,
    loading: false,
    nextPage: 1,
    pending: false,
    records: [],
    refreshing: false,
  };
}

const { locale, t } = useI18n();
const route = useRoute();
const router = useRouter();
const recordTabs = computed<RecordTab[]>(() => {
  if (props.kind === 'deposit') {
    return [
      {
        emptyKey: 'ledger.noDepositRecords',
        id: 'ALL',
        labelKey: 'ledger.statuses.all',
      },
      ...FinanceApi.DepositStatuses.map((status) => ({
        emptyKey: 'ledger.noDepositRecords',
        id: status,
        labelKey: depositStatusMessageKeys[status],
      })),
    ];
  }
  if (props.kind === 'withdrawal') {
    return [
      {
        emptyKey: 'ledger.noWithdrawalRecords',
        id: 'ALL',
        labelKey: 'ledger.statuses.all',
      },
      ...WITHDRAWAL_RECORD_TAB_IDS.map((tabId) => ({
        emptyKey: 'ledger.noWithdrawalRecords',
        id: tabId,
        labelKey: withdrawalRecordTabMessageKeys[tabId],
      })),
    ];
  }
  return [
    {
      emptyKey: 'ledger.noBalanceRecords',
      id: 'ALL',
      labelKey: 'ledger.statuses.all',
    },
    {
      emptyKey: 'ledger.noBalanceRecords',
      id: 'CASH_BONUS',
      labelKey: ledgerTypeMessageKeys.CASH_BONUS,
    },
  ];
});
const businessRecordTab = ref<RecordTabId>('ALL');
const activeTab = computed<RecordTabId>({
  get: () => {
    if (props.kind !== 'ledger') return businessRecordTab.value;
    return route.query.type === 'CASH_BONUS' ? 'CASH_BONUS' : 'ALL';
  },
  set: (tabId) => {
    if (props.kind !== 'ledger') {
      businessRecordTab.value = tabId;
      return;
    }
    void router.replace({
      query: {
        ...route.query,
        type: tabId === 'CASH_BONUS' ? tabId : undefined,
      },
    });
  },
});
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailError = ref(false);
const detailKind = ref<'deposit' | 'withdrawal'>();
const selectedResourceId = ref<string>();
const depositDetail = ref<FinanceApi.Deposit>();
const withdrawalDetail = ref<FinanceApi.Withdrawal>();
const continuing = ref(false);
const recordTabIds = new Set<RecordTabId>([
  'ALL',
  'CASH_BONUS',
  ...FinanceApi.DepositStatuses,
  ...WITHDRAWAL_RECORD_TAB_IDS,
]);
const tabStates = reactive(
  Object.fromEntries(
    [...recordTabIds].map((tabId) => [tabId, createTabState()]),
  ),
) as Record<RecordTabId, RecordTabState>;

function formatMoney(amount: string) {
  return formatNairaString(amount, locale.value);
}

function formatWithdrawalMoney(amount: string) {
  return formatWholeNairaString(amount, locale.value);
}

function formatSignedAmount(entry: DisplayRecord) {
  const sign = entry.direction === 'income' ? '+' : '−';
  const amount = entry.wholeAmount
    ? formatWithdrawalMoney(entry.amount)
    : formatMoney(entry.amount);
  return `${sign}${amount}`;
}

function toLedgerRecord(
  entry: FinanceApi.LedgerEntry,
  index: number,
): DisplayRecord {
  return {
    amount: entry.amount,
    createdAt: entry.createTime,
    createdAtLabel: formatDateTime(entry.createTime),
    detail: entry.balanceAfter,
    detailKey: 'ledger.balanceAfter',
    direction: entry.direction === 'INCOME' ? 'income' : 'expense',
    key: `ledger-${entry.createTime}-${entry.type}-${index}`,
    typeKey: ledgerTypeMessageKeys[entry.type],
    wholeAmount:
      entry.type === 'WITHDRAWAL_HOLD' || entry.type === 'WITHDRAWAL_RELEASE',
  };
}

function toDepositRecord(
  entry: FinanceApi.Deposit,
  index: number,
): DisplayRecord {
  return {
    amount: entry.principal,
    createdAt: entry.createTime,
    createdAtLabel: formatDateTime(entry.createTime),
    detail: t(depositStatusMessageKeys[entry.status]),
    detailKey: 'ledger.status',
    direction: 'income',
    key: `deposit-${entry.transactionNo}-${index}`,
    paidAmount: entry.paidAmount,
    resourceId: entry.transactionNo,
    status: entry.status,
    typeKey: 'ledger.deposit',
  };
}

function toWithdrawalRecord(
  entry: FinanceApi.Withdrawal,
  index: number,
): DisplayRecord {
  return {
    amount: entry.amount,
    createdAt: entry.createTime,
    createdAtLabel: formatDateTime(entry.createTime),
    detail: t(withdrawalStatusLabelKey(entry.status)),
    detailKey: 'ledger.status',
    direction: 'expense',
    key: `withdrawal-${entry.id}-${index}`,
    resourceId: entry.id,
    status: entry.status,
    typeKey: 'ledger.withdrawal',
    wholeAmount: true,
  };
}

function statusTone(status: DisplayRecord['status']) {
  switch (status) {
    case 'CANCELLED': {
      return 'neutral';
    }
    case 'PAID': {
      return 'success';
    }
    case 'REJECTED':
    case 'TRANSFER_FAILED': {
      return 'danger';
    }
    default: {
      return 'warning';
    }
  }
}

function withdrawalStatusLabelKey(status: FinanceApi.WithdrawalStatus) {
  return withdrawalStatusMessageKeys[status];
}

function isWithdrawalProcessing(status: FinanceApi.WithdrawalStatus) {
  return withdrawalStatusFilters.PROCESSING.includes(
    status as (typeof withdrawalStatusFilters.PROCESSING)[number],
  );
}

async function requestPage(tabId: RecordTabId, currentPage: number) {
  if (props.kind === 'deposit') {
    const page = await getDepositPage(
      currentPage,
      PAGE_SIZE,
      FinanceApi.DepositStatuses.find((status) => status === tabId),
    );
    return {
      ...page,
      list: page.list.map(toDepositRecord),
    };
  }
  if (props.kind === 'withdrawal') {
    const page = await getWithdrawalPage(
      currentPage,
      PAGE_SIZE,
      isWithdrawalRecordTabId(tabId)
        ? withdrawalStatusFilters[tabId]
        : undefined,
    );
    return {
      ...page,
      list: page.list.map(toWithdrawalRecord),
    };
  }
  const page = await getCustomerLedgerPage({
    currentPage,
    pageSize: PAGE_SIZE,
    ...(tabId === 'CASH_BONUS' ? { type: tabId } : {}),
  });
  return {
    ...page,
    list: page.list.map(toLedgerRecord),
  };
}

async function loadTab(tabId: RecordTabId, refresh = false) {
  const state = tabStates[tabId];
  if (state.pending || (!refresh && state.finished)) return;

  state.pending = true;
  state.loading = !refresh;
  state.refreshing = refresh;
  state.error = false;

  try {
    const page = await requestPage(tabId, refresh ? 1 : state.nextPage);
    if (refresh) {
      state.records.splice(0, state.records.length, ...page.list);
    } else {
      state.records.push(...page.list);
    }
    state.nextPage = page.currentPage + 1;
    state.finished = page.totalPage === 0 || page.currentPage >= page.totalPage;
  } catch {
    state.error = true;
  } finally {
    state.pending = false;
    state.loading = false;
    state.refreshing = false;
  }
}

function refreshTab(tabId: RecordTabId) {
  return loadTab(tabId, true);
}

function onLedgerTabKeydown(event: KeyboardEvent) {
  const { key, target } = event;
  if (
    props.kind !== 'ledger' ||
    !(target instanceof HTMLElement) ||
    target.getAttribute('role') !== 'tab' ||
    !['ArrowLeft', 'ArrowRight', 'End', 'Home'].includes(key)
  )
    return;

  const tabs = [
    ...(target.parentElement?.querySelectorAll<HTMLElement>('[role="tab"]') ??
      []),
  ];
  const destination = { End: tabs.at(-1), Home: tabs[0] };
  const next =
    key === 'End' || key === 'Home'
      ? destination[key]
      : tabs.find((tab) => tab !== target);
  if (!next) return;
  event.preventDefault();
  next.click();
  next.focus();
}

async function openRecordDetail(record: DisplayRecord) {
  if (!record.resourceId) return;
  selectedResourceId.value = record.resourceId;
  detailKind.value = props.kind === 'deposit' ? 'deposit' : 'withdrawal';
  detailOpen.value = true;
  await loadDetail();
}

async function loadDetail() {
  if (!selectedResourceId.value || !detailKind.value) return;
  detailLoading.value = true;
  detailError.value = false;
  depositDetail.value = undefined;
  withdrawalDetail.value = undefined;
  try {
    if (detailKind.value === 'deposit') {
      depositDetail.value = await getDeposit(selectedResourceId.value);
    } else {
      withdrawalDetail.value = await getWithdrawal(selectedResourceId.value);
    }
  } catch {
    detailError.value = true;
  } finally {
    detailLoading.value = false;
  }
}

async function continuePayment() {
  const deposit = depositDetail.value;
  if (!deposit?.canContinue || continuing.value) return;
  continuing.value = true;
  try {
    const result = await continueDeposit(deposit.transactionNo);
    window.location.assign(result.checkoutUrl);
  } finally {
    continuing.value = false;
  }
}

watch(activeTab, (tabId) => {
  const state = tabStates[tabId];
  if (!state.finished && !state.loading && state.records.length === 0) {
    void loadTab(tabId);
  }
});

onMounted(() => {
  void loadTab(activeTab.value);
  if (
    props.kind === 'deposit' &&
    typeof route.query.transactionNo === 'string'
  ) {
    selectedResourceId.value = route.query.transactionNo;
    detailKind.value = 'deposit';
    detailOpen.value = true;
    void loadDetail();
  }
});
</script>

<template>
  <van-tabs
    v-model:active="activeTab"
    animated
    class="ledger-records"
    :class="[
      `ledger-records--${props.kind}`,
      { 'ledger-records--embedded': embedded },
    ]"
    :lazy-render="false"
    :ellipsis="false"
    swipeable
    @keydown="onLedgerTabKeydown"
  >
    <van-tab
      v-for="tab in recordTabs"
      :key="tab.id"
      :name="tab.id"
      :title="t(tab.labelKey)"
      title-class="ledger-records__tab"
    >
      <section
        v-if="activeTab === tab.id"
        class="ledger-records__panel"
        :aria-label="t(tab.labelKey)"
      >
        <van-pull-refresh
          v-model="tabStates[tab.id].refreshing"
          class="ledger-records__refresh"
          :disabled="tabStates[tab.id].loading"
          :success-text="t('ledger.refreshSuccess')"
          @refresh="refreshTab(tab.id)"
        >
          <van-list
            v-model:error="tabStates[tab.id].error"
            v-model:loading="tabStates[tab.id].loading"
            class="ledger-records__loader"
            :error-text="t('ledger.loadError')"
            :finished="tabStates[tab.id].finished"
            :finished-text="
              tabStates[tab.id].records.length ? t('ledger.noMoreRecords') : ''
            "
            :immediate-check="false"
            :loading-text="t('ledger.loading')"
            @load="loadTab(tab.id)"
          >
            <div
              v-if="tabStates[tab.id].records.length"
              class="ledger-records__list"
            >
              <article
                v-for="record in tabStates[tab.id].records"
                :key="record.key"
                class="ledger-records__record"
                :class="{
                  'ledger-records__record--interactive': record.resourceId,
                }"
                :role="record.resourceId ? 'button' : undefined"
                :tabindex="record.resourceId ? 0 : undefined"
                @click="openRecordDetail(record)"
                @keydown.enter.prevent="openRecordDetail(record)"
                @keydown.space.prevent="openRecordDetail(record)"
              >
                <span class="ledger-records__record-icon" aria-hidden="true">
                  <van-icon
                    :name="record.direction === 'income' ? 'down' : 'upgrade'"
                  />
                </span>
                <div class="ledger-records__record-content">
                  <header class="ledger-records__record-header">
                    <h2 class="ledger-records__record-title">
                      {{ t(record.typeKey) }}
                    </h2>
                    <span
                      v-if="record.status"
                      class="ledger-records__status"
                      :class="`ledger-records__status--${statusTone(record.status)}`"
                    >
                      {{ record.detail }}
                    </span>
                    <strong
                      v-else
                      class="ledger-records__record-amount"
                      :class="`ledger-records__record-amount--${record.direction}`"
                    >
                      {{ formatSignedAmount(record) }}
                    </strong>
                  </header>

                  <dl
                    v-if="record.paidAmount !== undefined"
                    class="ledger-records__deposit-amounts"
                  >
                    <div
                      class="ledger-records__deposit-amount ledger-records__deposit-amount--requested"
                    >
                      <dt class="ledger-records__deposit-amount-label">
                        {{ t('ledger.depositAmount') }}
                      </dt>
                      <dd class="ledger-records__deposit-amount-value">
                        {{ formatMoney(record.amount) }}
                      </dd>
                    </div>
                    <div
                      class="ledger-records__deposit-amount ledger-records__deposit-amount--paid"
                    >
                      <dt class="ledger-records__deposit-amount-label">
                        {{ t('ledger.paidAmount') }}
                      </dt>
                      <dd class="ledger-records__deposit-amount-value">
                        {{ formatMoney(record.paidAmount) }}
                      </dd>
                    </div>
                  </dl>
                  <strong
                    v-else-if="record.resourceId"
                    class="ledger-records__withdrawal-amount"
                  >
                    {{ formatSignedAmount(record) }}
                  </strong>

                  <div class="ledger-records__record-footer">
                    <time
                      class="ledger-records__record-time"
                      :datetime="record.createdAt"
                    >
                      {{ record.createdAtLabel }}
                    </time>
                    <van-icon
                      v-if="record.resourceId"
                      name="arrow"
                      aria-hidden="true"
                    />
                  </div>
                  <dl
                    v-if="record.detailKey === 'ledger.balanceAfter'"
                    class="ledger-records__record-balance"
                  >
                    <dt>{{ t(record.detailKey) }}</dt>
                    <dd>{{ formatMoney(record.detail) }}</dd>
                  </dl>
                </div>
              </article>
            </div>

            <EmptyState
              v-else-if="
                tabStates[tab.id].finished &&
                !tabStates[tab.id].loading &&
                !tabStates[tab.id].error
              "
              class="ledger-records__empty"
              :description="t(tab.emptyKey)"
              icon="search"
            />
          </van-list>
        </van-pull-refresh>
      </section>
    </van-tab>
  </van-tabs>

  <van-popup
    v-model:show="detailOpen"
    class="ledger-records-detail"
    position="bottom"
    round
    :tabindex="0"
    :close-on-click-overlay="false"
    aria-modal="true"
    @keydown.esc="detailOpen = false"
    :aria-label="t(financeRecordDetailMessageKeys[detailKind ?? 'deposit'])"
  >
    <header class="ledger-records-detail__header">
      <h2>{{ t(financeRecordDetailMessageKeys[detailKind ?? 'deposit']) }}</h2>
      <button
        type="button"
        :aria-label="t('ledger.close')"
        @click="detailOpen = false"
      >
        <van-icon name="cross" aria-hidden="true" />
      </button>
    </header>
    <div class="ledger-records__detail">
      <van-loading v-if="detailLoading" vertical>
        {{ t('ledger.loading') }}
      </van-loading>
      <div v-else-if="detailError" class="ledger-records__detail-error">
        <p>{{ t('ledger.detailError') }}</p>
        <van-button size="small" type="primary" @click="loadDetail">
          {{ t('ledger.retry') }}
        </van-button>
      </div>
      <template v-else-if="depositDetail">
        <dl class="ledger-records__detail-list">
          <div class="ledger-records__detail-reference">
            <dt>{{ t('ledger.transactionNo') }}</dt>
            <dd>{{ depositDetail.transactionNo }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.status') }}</dt>
            <dd>{{ t(depositStatusMessageKeys[depositDetail.status]) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.paymentChannel') }}</dt>
            <dd>{{ depositDetail.channelTitle }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.principal') }}</dt>
            <dd>{{ formatMoney(depositDetail.principal) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.paidAmount') }}</dt>
            <dd>{{ formatMoney(depositDetail.paidAmount) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.gift') }}</dt>
            <dd>{{ formatMoney(depositDetail.gift) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.credit') }}</dt>
            <dd>{{ formatMoney(depositDetail.credit) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.createdAt') }}</dt>
            <dd>{{ formatDateTime(depositDetail.createTime) }}</dd>
          </div>
          <div v-if="depositDetail.paidTime">
            <dt>{{ t('ledger.paidAt') }}</dt>
            <dd>{{ formatDateTime(depositDetail.paidTime) }}</dd>
          </div>
        </dl>
        <van-button
          v-if="depositDetail.canContinue"
          block
          :loading="continuing"
          type="primary"
          @click="continuePayment"
        >
          {{ t('ledger.continuePayment') }}
        </van-button>
        <van-button
          v-else-if="depositDetail.status === 'CANCELLED'"
          block
          :to="{ name: 'deposit' }"
          type="primary"
        >
          {{ t('ledger.newDeposit') }}
        </van-button>
      </template>
      <template v-else-if="withdrawalDetail">
        <dl class="ledger-records__detail-list">
          <div>
            <dt>ID</dt>
            <dd>{{ withdrawalDetail.id }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.status') }}</dt>
            <dd>{{ t(withdrawalStatusLabelKey(withdrawalDetail.status)) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.bank') }}</dt>
            <dd>{{ withdrawalDetail.bankName }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.account') }}</dt>
            <dd>
              {{ withdrawalDetail.accountNumber }} ·
              {{ withdrawalDetail.accountHolder }}
            </dd>
          </div>
          <div>
            <dt>{{ t('ledger.amount') }}</dt>
            <dd>{{ formatWithdrawalMoney(withdrawalDetail.amount) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.fee') }}</dt>
            <dd>{{ formatWithdrawalMoney(withdrawalDetail.fee) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.netAmount') }}</dt>
            <dd>{{ formatWithdrawalMoney(withdrawalDetail.netAmount) }}</dd>
          </div>
          <div>
            <dt>{{ t('ledger.appliedAt') }}</dt>
            <dd>{{ formatDateTime(withdrawalDetail.createTime) }}</dd>
          </div>
          <div v-if="withdrawalDetail.reviewTime">
            <dt>{{ t('ledger.reviewedAt') }}</dt>
            <dd>{{ formatDateTime(withdrawalDetail.reviewTime) }}</dd>
          </div>
          <div v-if="withdrawalDetail.paidTime">
            <dt>{{ t('ledger.paidAt') }}</dt>
            <dd>{{ formatDateTime(withdrawalDetail.paidTime) }}</dd>
          </div>
          <div v-if="withdrawalDetail.rejectionReason">
            <dt>{{ t('ledger.rejectionReason') }}</dt>
            <dd>{{ withdrawalDetail.rejectionReason }}</dd>
          </div>
        </dl>
        <p
          v-if="isWithdrawalProcessing(withdrawalDetail.status)"
          class="ledger-records__detail-notice"
        >
          {{ t('ledger.processingNotice') }}
        </p>
        <p
          v-if="withdrawalDetail.status === 'REJECTED'"
          class="ledger-records__detail-notice"
        >
          {{
            t('ledger.rejectedNotice', {
              amount: formatWithdrawalMoney(withdrawalDetail.amount),
            })
          }}
        </p>
        <p
          v-if="withdrawalDetail.status === 'TRANSFER_FAILED'"
          class="ledger-records__detail-notice"
        >
          {{
            t('ledger.transferFailedNotice', {
              amount: formatWithdrawalMoney(withdrawalDetail.amount),
            })
          }}
        </p>
      </template>
    </div>
  </van-popup>
</template>

<style scoped lang="scss">
.ledger-records {
  --page-inset: 16px;

  min-height: calc(100dvh - var(--van-nav-bar-height));

  &--embedded {
    min-height: 0;
  }

  :deep(.van-tabs__wrap) {
    position: sticky;
    top: calc(var(--van-nav-bar-height) + env(safe-area-inset-top));
    z-index: 2;
    height: auto;
    padding: 12px var(--page-inset);
    background: var(--color-canvas);
  }

  :deep(.van-tabs__nav) {
    gap: 4px;
    padding: 4px;
    background: var(--color-recessed);
    border-radius: var(--radius-icon);
  }

  :deep(.van-tab) {
    flex: 1 0 auto;
    min-height: 40px;
    padding: 8px 12px;
    font-size: 13px;
    line-height: 20px;
    color: var(--color-text-2);
    border-radius: var(--radius-button);
    transition:
      color var(--motion-duration) ease,
      background var(--motion-duration) ease;
  }

  :deep(.van-tab__text) {
    white-space: nowrap;
  }

  :deep(.van-tab--active) {
    font-weight: 600;
    color: var(--color-on-primary);
    background: var(--color-primary);
  }

  :deep(.van-tab:focus-visible) {
    outline: 2px solid var(--color-focus);
    outline-offset: -2px;
  }

  :deep(.van-tabs__line) {
    display: none;
  }

  &__panel {
    min-height: calc(100dvh - var(--van-nav-bar-height) - 72px);
    padding: 8px var(--page-inset) max(24px, env(safe-area-inset-bottom));
  }

  &--embedded &__panel {
    min-height: 0;
    padding: 0 0 16px;
  }

  &__list {
    padding: 0 12px;
    background: var(--color-recessed);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);
  }

  &__record {
    display: grid;
    grid-template-columns: 32px minmax(0, 1fr);
    gap: 10px;
    padding: 16px 0;

    & + & {
      border-top: 1px solid var(--color-edge);
    }

    &--interactive {
      cursor: pointer;
      transition: opacity var(--motion-duration) ease;
    }

    &--interactive:active {
      opacity: 0.65;
    }

    &--interactive:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 4px;
      border-radius: var(--radius-button);
    }
  }

  &__record-icon {
    display: grid;
    place-items: center;
    width: 32px;
    height: 34px;
    font-size: 18px;
    color: var(--color-text-2);
    background: var(--color-surface-soft);
    border-radius: var(--radius-button);
  }

  &__record-content {
    min-width: 0;
  }

  &__record-header {
    display: flex;
    flex-wrap: wrap;
    gap: 4px 10px;
    align-items: baseline;
    justify-content: space-between;
  }

  &__record-title {
    flex: 1 1 90px;
    min-width: 0;
    margin: 0;
    font-size: 14px;
    font-weight: 500;
    line-height: 21px;
    overflow-wrap: anywhere;
  }

  &__record-amount {
    min-width: 0;
    max-width: 100%;
    font-size: 17px;
    font-weight: 550;
    font-variant-numeric: tabular-nums;
    line-height: 24px;
    letter-spacing: -0.02em;
    overflow-wrap: anywhere;

    &--income {
      color: var(--color-success);
    }

    &--expense {
      color: var(--color-text);
    }
  }

  &__status {
    display: inline-flex;
    gap: 6px;
    align-items: center;
    font-size: 12px;
    line-height: 20px;
    color: var(--color-text-2);

    &::before {
      width: 5px;
      height: 5px;
      content: '';
      background: currentcolor;
      border-radius: 50%;
    }

    &--success {
      color: var(--color-success);
    }

    &--warning {
      color: var(--color-warning);
    }

    &--danger {
      color: var(--color-danger);
    }
  }

  &__deposit-amounts {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
    margin: 16px 0 12px;
  }

  &__deposit-amount {
    min-width: 0;
  }

  &__deposit-amount-label {
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);
  }

  &__deposit-amount-value {
    margin: 4px 0 0;
    font-size: 18px;
    font-weight: 550;
    font-variant-numeric: tabular-nums;
    line-height: 24px;
    letter-spacing: -0.02em;
    overflow-wrap: anywhere;
  }

  &__deposit-amount--paid &__deposit-amount-value {
    color: var(--color-text-2);
  }

  &__withdrawal-amount {
    display: block;
    margin: 12px 0 8px;
    font-size: 23px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 30px;
    letter-spacing: -0.02em;
    overflow-wrap: anywhere;
  }

  &__record-footer {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: space-between;
    margin-top: 5px;
    color: var(--color-text-3);
  }

  &__record-time {
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    line-height: 18px;
  }

  &__record-balance {
    display: flex;
    flex-wrap: wrap;
    gap: 2px 6px;
    margin: 6px 0 0;
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);

    dd {
      margin: 0;
      font-variant-numeric: tabular-nums;
      overflow-wrap: anywhere;
    }
  }

  &__empty {
    min-height: 300px;
    padding: 64px 0 32px;
  }

  &--embedded &__empty {
    min-height: 152px;
    padding: 28px 0 16px;
  }

  &__detail {
    display: grid;
    gap: 20px;
    padding: 0 22px max(28px, env(safe-area-inset-bottom));
    overflow-y: auto;
  }

  &__detail-error {
    display: grid;
    gap: 16px;
    justify-items: center;
    padding: 32px 0;
    text-align: center;

    p {
      margin: 0;
      color: var(--color-text-2);
    }
  }

  &__detail-list {
    margin: 0;

    div {
      display: grid;
      grid-template-columns: minmax(0, 0.85fr) minmax(0, 1.15fr);
      gap: 20px;
      padding: 14px 0;
      border-bottom: 1px solid var(--color-edge);
    }

    dt {
      font-size: 13px;
      color: var(--color-text-2);
    }

    dd {
      min-width: 0;
      margin: 0;
      font-size: 14px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      text-align: right;
      overflow-wrap: anywhere;
    }
  }

  &__detail-list &__detail-reference {
    grid-template-columns: minmax(0, 1fr);
    gap: 6px;

    dd {
      text-align: left;
    }
  }

  &__detail-notice {
    padding: 14px 16px;
    margin: 0;
    font-size: 13px;
    line-height: 21px;
    color: var(--color-text-2);
    background: var(--color-recessed);
    border-radius: var(--radius-button);
  }
}

.ledger-records-detail {
  left: 50%;
  display: flex;
  flex-direction: column;
  width: 100%;
  max-width: var(--mobile-page-width);
  max-height: 86dvh;
  background: var(--color-surface-solid);
  translate: -50% 0;

  &__header {
    display: flex;
    flex-shrink: 0;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    padding: 12px 12px 8px 22px;

    h2 {
      margin: 0;
      font-size: 20px;
      font-weight: 550;
      line-height: 28px;
    }

    button {
      display: grid;
      flex-shrink: 0;
      place-items: center;
      width: 44px;
      height: 44px;
      padding: 0;
      font-size: 20px;
      color: var(--color-text-2);
      cursor: pointer;
      background: transparent;
      border: 0;
      border-radius: var(--radius-button);
    }

    button:focus-visible {
      outline: 2px solid var(--color-focus);
    }
  }
}

@media (max-width: 359px) {
  .ledger-records {
    :deep(.van-tab) {
      padding: 8px;
      font-size: 12px;
    }

    &__record {
      grid-template-columns: 28px minmax(0, 1fr);
    }

    &__record-icon {
      width: 28px;
      height: 30px;
      font-size: 16px;
    }

    &__deposit-amounts {
      column-gap: 8px;
    }

    &__deposit-amount-value {
      font-size: 16px;
    }
  }
}
</style>
