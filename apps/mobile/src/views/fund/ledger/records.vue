<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

defineProps<{
  embedded?: boolean;
}>();

type LedgerDirection = 'expense' | 'income';
type LedgerTabId = 'deposit' | 'ledger' | 'withdrawal';

interface LedgerEntry {
  amount: number;
  balanceAfter: number;
  createdAt: string;
  createdAtLabel: string;
  direction: LedgerDirection;
  id: number;
  typeKey: string;
}

interface LedgerTab {
  emptyKey: string;
  id: LedgerTabId;
  labelKey: string;
}

interface LedgerTabState {
  error: boolean;
  failedOnce: boolean;
  finished: boolean;
  loading: boolean;
  offset: number;
  pending: boolean;
  records: LedgerEntry[];
  refreshing: boolean;
}

const PAGE_SIZE = 3;
const STATIC_LOAD_DELAY = 120;
const balanceRecords: LedgerEntry[] = Array.from({ length: 8 }, (_, index) => ({
  amount: 1000,
  balanceAfter: 1000,
  createdAt: '2026-07-26T15:35:39+08:00',
  createdAtLabel: '2026-07-26 15:35:39',
  direction: 'income',
  id: index + 1,
  typeKey: 'ledger.registrationGift',
}));
const ledgerTabs: LedgerTab[] = [
  {
    emptyKey: 'ledger.noBalanceRecords',
    id: 'ledger',
    labelKey: 'ledger.balanceDetails',
  },
  {
    emptyKey: 'ledger.noDepositRecords',
    id: 'deposit',
    labelKey: 'ledger.depositRecords',
  },
  {
    emptyKey: 'ledger.noWithdrawalRecords',
    id: 'withdrawal',
    labelKey: 'ledger.withdrawalRecords',
  },
];
const ledgerSources: Record<LedgerTabId, LedgerEntry[]> = {
  deposit: [],
  ledger: balanceRecords,
  withdrawal: [],
};

function createTabState(): LedgerTabState {
  return {
    error: false,
    failedOnce: false,
    finished: false,
    loading: false,
    offset: 0,
    pending: false,
    records: [],
    refreshing: false,
  };
}

const { locale, t } = useI18n();
const activeTab = ref<LedgerTabId>('ledger');
const tabStates = reactive<Record<LedgerTabId, LedgerTabState>>({
  deposit: createTabState(),
  ledger: createTabState(),
  withdrawal: createTabState(),
});
const moneyFormatter = computed(
  () =>
    new Intl.NumberFormat(locale.value, {
      currency: 'NGN',
      currencyDisplay: 'narrowSymbol',
      minimumFractionDigits: 2,
      style: 'currency',
    }),
);

function formatMoney(amount: number) {
  return moneyFormatter.value.format(amount);
}

function formatSignedAmount(entry: LedgerEntry) {
  const sign = entry.direction === 'income' ? '+' : '−';
  return `${sign}${formatMoney(Math.abs(entry.amount))}`;
}

function waitForStaticLoad() {
  return new Promise<void>((resolve) => {
    setTimeout(resolve, STATIC_LOAD_DELAY);
  });
}

async function loadTab(tabId: LedgerTabId) {
  const state = tabStates[tabId];
  if (state.pending || state.finished) return;

  state.pending = true;
  state.loading = true;
  state.error = false;

  try {
    await waitForStaticLoad();

    if (tabId === 'withdrawal' && !state.failedOnce) {
      state.failedOnce = true;
      state.error = true;
      return;
    }

    const source = ledgerSources[tabId];
    const records = source.slice(state.offset, state.offset + PAGE_SIZE);
    state.records.push(...records);
    state.offset += records.length;
    state.finished = state.offset >= source.length;
  } finally {
    state.pending = false;
    state.loading = false;
    state.refreshing = false;
  }
}

async function refreshTab(tabId: LedgerTabId) {
  const state = tabStates[tabId];
  if (state.pending) return;

  state.refreshing = true;
  state.error = false;
  state.finished = false;
  state.offset = 0;
  state.records.splice(0);
  await loadTab(tabId);
}

watch(activeTab, (tabId) => {
  const state = tabStates[tabId];
  if (
    !state.error &&
    !state.finished &&
    !state.loading &&
    state.records.length === 0
  ) {
    void loadTab(tabId);
  }
});

onMounted(() => {
  void loadTab(activeTab.value);
});
</script>

<template>
  <van-tabs
    v-model:active="activeTab"
    animated
    class="ledger-records"
    :class="{ 'ledger-records--embedded': embedded }"
    :lazy-render="false"
    swipeable
  >
    <van-tab
      v-for="tab in ledgerTabs"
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
                :key="record.id"
                class="ledger-records__record"
              >
                <header class="ledger-records__record-header">
                  <h2 class="ledger-records__record-title">
                    {{ t(record.typeKey) }}
                  </h2>
                  <strong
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
                  <dt>{{ t('ledger.balanceAfter') }}</dt>
                  <dd>{{ formatMoney(record.balanceAfter) }}</dd>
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
</template>

<style scoped lang="scss">
.ledger-records {
  min-height: calc(100dvh - var(--van-nav-bar-height));

  &--embedded {
    min-height: 0;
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
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 0;
    padding: 0 12px;
    background: transparent;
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
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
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
