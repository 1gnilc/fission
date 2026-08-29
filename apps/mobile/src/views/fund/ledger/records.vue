<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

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
  | 'ledger'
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
      id: 'ledger',
      labelKey: 'ledger.balanceDetails',
    },
  ];
});
const activeTab = ref<RecordTabId>(props.kind === 'ledger' ? 'ledger' : 'ALL');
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
  'ledger',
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
    typeKey: 'ledger.withdrawal',
    wholeAmount: true,
  };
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
    swipeable
  >
    <van-tab
      v-for="tab in recordTabs"
      :key="tab.id"
      :name="tab.id"
      :title="t(tab.labelKey)"
      :title-class="props.kind === 'ledger' ? undefined : 'ledger-records__tab'"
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
                <header class="ledger-records__record-header">
                  <h2 class="ledger-records__record-title">
                    {{ t(record.typeKey) }}
                  </h2>
                  <div
                    v-if="record.paidAmount !== undefined"
                    class="ledger-records__deposit-amounts"
                  >
                    <div
                      class="ledger-records__deposit-amount ledger-records__deposit-amount--requested"
                    >
                      <span class="ledger-records__deposit-amount-label">
                        {{ t('ledger.depositAmount') }}
                      </span>
                      <strong class="ledger-records__deposit-amount-value">
                        {{ formatMoney(record.amount) }}
                      </strong>
                    </div>
                    <div
                      class="ledger-records__deposit-amount ledger-records__deposit-amount--paid"
                    >
                      <span class="ledger-records__deposit-amount-label">
                        {{ t('ledger.paidAmount') }}
                      </span>
                      <strong class="ledger-records__deposit-amount-value">
                        {{ formatMoney(record.paidAmount) }}
                      </strong>
                    </div>
                  </div>
                  <strong
                    v-else
                    class="ledger-records__record-amount"
                    :class="`ledger-records__record-amount--${record.direction}`"
                  >
                    {{ formatSignedAmount(record) }}
                  </strong>
                </header>

                <time
                  class="ledger-records__record-time"
                  :datetime="record.createdAt"
                >
                  {{ record.createdAtLabel }}
                </time>

                <dl class="ledger-records__record-balance">
                  <dt>{{ t(record.detailKey) }}</dt>
                  <dd>
                    {{
                      record.detailKey === 'ledger.balanceAfter'
                        ? formatMoney(record.detail)
                        : record.detail
                    }}
                  </dd>
                </dl>
              </article>
            </div>

            <van-empty
              v-else-if="
                tabStates[tab.id].finished &&
                !tabStates[tab.id].loading &&
                !tabStates[tab.id].error
              "
              class="ledger-records__empty"
              :description="t(tab.emptyKey)"
              image="search"
            />
          </van-list>
        </van-pull-refresh>
      </section>
    </van-tab>
  </van-tabs>

  <van-dialog
    v-model:show="detailOpen"
    :confirm-button-text="t('ledger.close')"
    :title="t(financeRecordDetailMessageKeys[detailKind ?? 'deposit'])"
  >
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
          <div>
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
  </van-dialog>
</template>

<style scoped lang="scss">
.ledger-records {
  min-height: calc(100dvh - var(--van-nav-bar-height));

  &--embedded {
    min-height: 0;
  }

  &--ledger :deep(.van-tabs__wrap) {
    display: none;
  }

  :deep(.van-tabs__wrap) {
    position: sticky;
    top: var(--van-nav-bar-height);
    z-index: 2;
    height: auto;
    background: var(--color-nav);
    border-bottom: 1px solid var(--color-border);
  }

  :deep(.van-tabs__nav) {
    display: grid;
    gap: 0;
    padding: 0 12px;
    background: transparent;
  }

  &--deposit :deep(.van-tabs__nav) {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  &--withdrawal :deep(.van-tabs__nav) {
    grid-template-columns: repeat(5, minmax(0, 1fr));
  }

  :deep(.van-tab) {
    min-width: 0;
    min-height: 48px;
    padding: 10px 6px;
    overflow: hidden;
    font-size: 13px;
    line-height: 18px;
    color: var(--color-text-2);
    background: transparent;
    transition: color 160ms ease;
  }

  :deep(.van-tab__text) {
    max-width: 100%;
    text-align: center;
    overflow-wrap: anywhere;
    white-space: normal;
  }

  :deep(.van-tab--active) {
    font-weight: 650;
    color: var(--color-primary);
  }

  :deep(.van-tab:focus-visible) {
    outline: 2px solid var(--color-focus);
    outline-offset: -2px;
  }

  :deep(.van-tabs__line) {
    bottom: 0;
    display: block;
    width: 28px !important;
    height: 3px;
    background: var(--color-primary);
    border-radius: var(--radius-round);
  }

  &__panel {
    min-height: calc(100dvh - var(--van-nav-bar-height) - 58px);
    padding: 16px 16px max(24px, env(safe-area-inset-bottom));
  }

  &--ledger &__panel {
    min-height: calc(100dvh - var(--van-nav-bar-height));
  }

  &--embedded &__panel {
    min-height: 0;
    padding-bottom: 16px;
  }

  &__list {
    display: grid;
    gap: 12px;
  }

  &__record {
    display: grid;
    gap: 8px;
    padding: 16px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;

    &--interactive {
      cursor: pointer;
    }

    &--interactive:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__record-header {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 16px;
    align-items: start;
  }

  &__record-title {
    min-width: 0;
    margin: 0;
    font-size: 14px;
    font-weight: 650;
    line-height: 20px;
    letter-spacing: 0;
    overflow-wrap: anywhere;
  }

  &__record-amount {
    font-size: 18px;
    font-variant-numeric: tabular-nums;
    line-height: 22px;
    text-align: right;
    white-space: nowrap;

    &--income {
      color: var(--color-success);
    }

    &--expense {
      color: var(--color-danger);
    }
  }

  &__deposit-amounts {
    display: grid;
    gap: 4px;
    justify-items: end;
  }

  &__deposit-amount {
    display: flex;
    gap: 8px;
    align-items: baseline;
    font-variant-numeric: tabular-nums;

    &--requested .ledger-records__deposit-amount-value {
      color: var(--color-primary);
    }

    &--paid .ledger-records__deposit-amount-value {
      color: var(--color-success);
    }
  }

  &__deposit-amount-label {
    font-size: 11px;
    line-height: 16px;
    color: var(--color-text-2);
    white-space: nowrap;
  }

  &__deposit-amount-value {
    font-size: 16px;
    line-height: 20px;
    white-space: nowrap;
  }

  &__record-time {
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    line-height: 18px;
    color: var(--color-text-2);
  }

  &__record-balance {
    display: flex;
    gap: 16px;
    align-items: center;
    justify-content: space-between;
    min-height: 36px;
    padding-top: 9px;
    margin: 2px 0 0;
    font-size: 12px;
    line-height: 18px;
    border-top: 1px solid var(--color-border);

    dt {
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-weight: 650;
      font-variant-numeric: tabular-nums;
    }
  }

  &__empty {
    min-height: calc(100dvh - var(--van-nav-bar-height) - 90px);
    padding: 72px 0 24px;
  }

  &--embedded &__empty {
    min-height: 152px;
    padding: 28px 0 16px;
  }

  &--embedded &__empty :deep(.van-empty__image) {
    width: 72px;
    height: 72px;
  }

  &__detail {
    display: grid;
    gap: 16px;
    max-height: min(64dvh, 560px);
    padding: 8px 16px 20px;
    overflow-y: auto;
  }

  &__detail-error {
    display: grid;
    gap: 12px;
    justify-items: center;
    padding: 24px 0;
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
      grid-template-columns: minmax(100px, 0.42fr) minmax(0, 1fr);
      gap: 12px;
      padding: 10px 0;
      border-bottom: 1px solid var(--color-border);
    }

    dt {
      color: var(--color-text-2);
    }

    dd {
      min-width: 0;
      margin: 0;
      font-weight: 600;
      text-align: right;
      overflow-wrap: anywhere;
    }
  }

  &__detail-notice {
    padding: 12px;
    margin: 0;
    line-height: 20px;
    color: var(--color-text-2);
    background: var(--color-surface-deep);
    border-radius: 8px;
  }
}

@media (max-width: 359px) {
  .ledger-records {
    :deep(.van-tabs__nav) {
      gap: 0;
      padding-right: 8px;
      padding-left: 8px;
    }

    :deep(.van-tab) {
      padding-right: 5px;
      padding-left: 5px;
      font-size: 12px;
    }

    &__panel {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__record {
      padding: 14px;
    }

    &__record-header {
      gap: 10px;
    }
  }
}
</style>
