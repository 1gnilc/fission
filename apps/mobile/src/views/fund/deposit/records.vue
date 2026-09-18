<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

import { formatDateTime } from '@vben/utils';

import {
  continueDeposit,
  FinanceApi,
  getDeposit,
  getDepositPage,
} from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { usePagination } from '#/composables/pagination';
import { formatNairaString } from '#/utils/money';

import { depositStatusMessageKeys } from '../message-keys';

const { locale, t } = useI18n();
const route = useRoute();
const tabs = reactive([
  {
    id: 'ALL',
    labelKey: 'deposit.record.statuses.all',
    pagination: createPagination(),
  },
  ...FinanceApi.DepositStatuses.map((status) => ({
    id: status,
    labelKey: depositStatusMessageKeys[status],
    pagination: createPagination(status),
  })),
]);
const activeTab = ref('ALL');
const activePagination = computed(
  () => tabs.find((tab) => tab.id === activeTab.value)?.pagination,
);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailError = ref(false);
const transactionNo = ref<string>();
const depositDetail = ref<FinanceApi.Deposit>();
const continuing = ref(false);

function createPagination(status?: FinanceApi.DepositStatus) {
  return usePagination({
    pageSize: 10,
    loadPage: ({ currentPage, pageSize }) =>
      getDepositPage(currentPage, pageSize, status),
  });
}
function formatMoney(amount: string) {
  return formatNairaString(amount, locale.value);
}
async function openDetail(deposit: FinanceApi.Deposit) {
  transactionNo.value = deposit.transactionNo;
  detailOpen.value = true;
  await loadDetail();
}
async function loadDetail() {
  if (!transactionNo.value) return;
  detailLoading.value = true;
  detailError.value = false;
  depositDetail.value = undefined;
  try {
    depositDetail.value = await getDeposit(transactionNo.value);
  } catch {
    detailError.value = true;
  } finally {
    detailLoading.value = false;
  }
}
/** 沿用当前充值记录继续付款，不创建新充值；是否仍可继续由 Server 的 canContinue 和续付接口裁决。 */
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

function loadActiveTab() {
  const pagination = activePagination.value;
  if (pagination && pagination.items.length === 0 && !pagination.finished) {
    void pagination.loadMore();
  }
}
watch(activeTab, loadActiveTab);
onMounted(() => {
  loadActiveTab();
  if (typeof route.query.transactionNo === 'string') {
    transactionNo.value = route.query.transactionNo;
    detailOpen.value = true;
    void loadDetail();
  }
});
</script>

<template>
  <main class="mobile-page deposit-records-page">
    <NavBar left-arrow :title="t('deposit.records')" />
    <van-tabs
      v-model:active="activeTab"
      animated
      class="deposit-records"
      :lazy-render="false"
      swipeable
    >
      <van-tab
        v-for="tab in tabs"
        :key="tab.id"
        :name="tab.id"
        :title="t(tab.labelKey)"
        title-class="deposit-records__tab"
      >
        <section
          v-if="activeTab === tab.id"
          class="deposit-records__panel"
          :aria-label="t(tab.labelKey)"
        >
          <van-pull-refresh
            v-model="tab.pagination.refreshing"
            class="deposit-records__refresh"
            :disabled="tab.pagination.loading"
            :success-text="t('deposit.record.refreshSuccess')"
            @refresh="tab.pagination.refresh"
          >
            <van-list
              v-model:error="tab.pagination.error"
              v-model:loading="tab.pagination.loading"
              class="deposit-records__loader"
              :error-text="t('deposit.record.loadError')"
              :finished="tab.pagination.finished"
              :finished-text="
                tab.pagination.items.length
                  ? t('deposit.record.noMoreRecords')
                  : ''
              "
              :immediate-check="false"
              :loading-text="t('deposit.record.loading')"
              @load="tab.pagination.loadMore"
            >
              <div
                v-if="tab.pagination.items.length"
                class="deposit-records__list"
              >
                <article
                  v-for="deposit in tab.pagination.items"
                  :key="deposit.transactionNo"
                  class="deposit-records__record deposit-records__record--interactive"
                  role="button"
                  tabindex="0"
                  @click="openDetail(deposit)"
                  @keydown.enter.prevent="openDetail(deposit)"
                  @keydown.space.prevent="openDetail(deposit)"
                >
                  <header class="deposit-records__record-header">
                    <h2 class="deposit-records__record-title">
                      {{ t('deposit.record.deposit') }}
                    </h2>
                    <div class="deposit-records__amounts">
                      <div
                        class="deposit-records__amount deposit-records__amount--requested"
                      >
                        <span class="deposit-records__amount-label">
                          {{ t('deposit.record.depositAmount') }}
                        </span>
                        <strong class="deposit-records__amount-value">
                          {{ formatMoney(deposit.principal) }}
                        </strong>
                      </div>
                      <div
                        class="deposit-records__amount deposit-records__amount--paid"
                      >
                        <span class="deposit-records__amount-label">
                          {{ t('deposit.record.paidAmount') }}
                        </span>
                        <strong class="deposit-records__amount-value">
                          {{ formatMoney(deposit.paidAmount) }}
                        </strong>
                      </div>
                    </div>
                  </header>
                  <time
                    class="deposit-records__record-time"
                    :datetime="deposit.createTime"
                  >
                    {{ formatDateTime(deposit.createTime) }}
                  </time>
                  <dl class="deposit-records__record-status">
                    <dt>{{ t('deposit.record.status') }}</dt>
                    <dd>{{ t(depositStatusMessageKeys[deposit.status]) }}</dd>
                  </dl>
                </article>
              </div>
              <van-empty
                v-else-if="
                  tab.pagination.finished &&
                  !tab.pagination.loading &&
                  !tab.pagination.error
                "
                class="deposit-records__empty"
                :description="t('deposit.record.noDepositRecords')"
                image="search"
              />
            </van-list>
          </van-pull-refresh>
        </section>
      </van-tab>
    </van-tabs>
    <van-dialog
      v-model:show="detailOpen"
      :confirm-button-text="t('deposit.record.close')"
      :title="t('deposit.record.detailTitle')"
    >
      <div class="deposit-records__detail">
        <van-loading v-if="detailLoading" vertical>
          {{ t('deposit.record.loading') }}
        </van-loading>
        <div v-else-if="detailError" class="deposit-records__detail-error">
          <p>{{ t('deposit.record.detailError') }}</p>
          <van-button size="small" type="primary" @click="loadDetail">
            {{ t('deposit.record.retry') }}
          </van-button>
        </div>
        <template v-else-if="depositDetail">
          <dl class="deposit-records__detail-list">
            <div>
              <dt>{{ t('deposit.record.transactionNo') }}</dt>
              <dd>{{ depositDetail.transactionNo }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.status') }}</dt>
              <dd>{{ t(depositStatusMessageKeys[depositDetail.status]) }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.paymentChannel') }}</dt>
              <dd>{{ depositDetail.channelTitle }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.principal') }}</dt>
              <dd>{{ formatMoney(depositDetail.principal) }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.paidAmount') }}</dt>
              <dd>{{ formatMoney(depositDetail.paidAmount) }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.gift') }}</dt>
              <dd>{{ formatMoney(depositDetail.gift) }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.credit') }}</dt>
              <dd>{{ formatMoney(depositDetail.credit) }}</dd>
            </div>
            <div>
              <dt>{{ t('deposit.record.createdAt') }}</dt>
              <dd>{{ formatDateTime(depositDetail.createTime) }}</dd>
            </div>
            <div v-if="depositDetail.paidTime">
              <dt>{{ t('deposit.record.paidAt') }}</dt>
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
            {{ t('deposit.record.continuePayment') }}
          </van-button>
          <van-button
            v-else-if="depositDetail.status === 'CANCELLED'"
            block
            :to="{ name: 'deposit' }"
            type="primary"
          >
            {{ t('deposit.record.newDeposit') }}
          </van-button>
        </template>
      </div>
    </van-dialog>
  </main>
</template>

<style scoped lang="scss">
.deposit-records-page {
  overflow-x: clip;
}

.deposit-records {
  min-height: calc(100dvh - var(--van-nav-bar-height));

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
    grid-template-columns: repeat(4, minmax(0, 1fr));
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

  &__amounts {
    display: grid;
    gap: 4px;
    justify-items: end;
  }

  &__amount {
    display: flex;
    gap: 8px;
    align-items: baseline;
    font-variant-numeric: tabular-nums;

    &--requested .deposit-records__amount-value {
      color: var(--color-primary);
    }

    &--paid .deposit-records__amount-value {
      color: var(--color-success);
    }
  }

  &__amount-label {
    font-size: 11px;
    line-height: 16px;
    color: var(--color-text-2);
    white-space: nowrap;
  }

  &__amount-value {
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

  &__record-status {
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
}

@media (max-width: 359px) {
  .deposit-records {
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
