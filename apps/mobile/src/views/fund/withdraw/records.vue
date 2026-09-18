<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { FinanceApi, getWithdrawal, getWithdrawalPage } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { usePagination } from '#/composables/pagination';
import { formatWholeNairaString } from '#/utils/money';

import { withdrawalStatusMessageKeys } from '../message-keys';

/** 提现记录页的状态分组选项，多个执行中状态合并展示。 */
const withdrawalStatusGroups = {
  PROCESSING: {
    labelKey: 'withdraw.record.statusGroups.processing',
    statuses: [
      'PENDING',
      'APPROVED',
      'TRANSFER_INITIATING',
      'TRANSFERRING',
      'TRANSFER_RETRY_PENDING',
    ],
  },
  REJECTED: {
    labelKey: 'withdraw.record.statuses.REJECTED',
    statuses: ['REJECTED'],
  },
  PAID: { labelKey: 'withdraw.record.statuses.PAID', statuses: ['PAID'] },
  TRANSFER_FAILED: {
    labelKey: 'withdraw.record.statuses.TRANSFER_FAILED',
    statuses: ['TRANSFER_FAILED'],
  },
} as const satisfies Record<
  string,
  {
    /** 该分组标签的本地化消息键。 */
    labelKey: string;
    /** 分组包含的提现业务状态，用于列表查询。 */
    statuses: readonly FinanceApi.WithdrawalStatus[];
  }
>;
const { locale, t } = useI18n();
const tabs = reactive([
  {
    id: 'ALL',
    labelKey: 'withdraw.record.statuses.all',
    pagination: createPagination(),
  },
  ...Object.entries(withdrawalStatusGroups).map(
    ([id, { labelKey, statuses }]) => ({
      id,
      labelKey,
      pagination: createPagination(statuses),
    }),
  ),
]);
const activeTab = ref('ALL');
const activePagination = computed(
  () => tabs.find((tab) => tab.id === activeTab.value)?.pagination,
);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailError = ref(false);
const withdrawalId = ref<string>();
const withdrawalDetail = ref<FinanceApi.Withdrawal>();

function createPagination(statuses?: readonly FinanceApi.WithdrawalStatus[]) {
  return usePagination({
    pageSize: 10,
    loadPage: ({ currentPage, pageSize }) =>
      getWithdrawalPage(currentPage, pageSize, statuses),
  });
}
function formatWithdrawalMoney(amount: string) {
  return formatWholeNairaString(amount, locale.value);
}
/** 处理中包含待审核、待发起、发起不确定、已受理和可重试状态，不把某次尝试失败等同于提现终止。 */
function isWithdrawalProcessing(status: FinanceApi.WithdrawalStatus) {
  return withdrawalStatusGroups.PROCESSING.statuses.some(
    (processingStatus) => processingStatus === status,
  );
}
async function openDetail(withdrawal: FinanceApi.Withdrawal) {
  withdrawalId.value = withdrawal.id;
  detailOpen.value = true;
  await loadDetail();
}
async function loadDetail() {
  if (!withdrawalId.value) return;
  detailLoading.value = true;
  detailError.value = false;
  withdrawalDetail.value = undefined;
  try {
    withdrawalDetail.value = await getWithdrawal(withdrawalId.value);
  } catch {
    detailError.value = true;
  } finally {
    detailLoading.value = false;
  }
}
function loadActiveTab() {
  const pagination = activePagination.value;
  if (pagination && pagination.items.length === 0 && !pagination.finished) {
    void pagination.loadMore();
  }
}
watch(activeTab, loadActiveTab);
onMounted(loadActiveTab);
</script>

<template>
  <main class="mobile-page withdrawal-records-page">
    <NavBar left-arrow :title="t('withdraw.records')" />
    <van-tabs
      v-model:active="activeTab"
      animated
      class="withdrawal-records"
      :lazy-render="false"
      swipeable
    >
      <van-tab
        v-for="tab in tabs"
        :key="tab.id"
        :name="tab.id"
        :title="t(tab.labelKey)"
        title-class="withdrawal-records__tab"
      >
        <section
          v-if="activeTab === tab.id"
          class="withdrawal-records__panel"
          :aria-label="t(tab.labelKey)"
        >
          <van-pull-refresh
            v-model="tab.pagination.refreshing"
            class="withdrawal-records__refresh"
            :disabled="tab.pagination.loading"
            :success-text="t('withdraw.record.refreshSuccess')"
            @refresh="tab.pagination.refresh"
          >
            <van-list
              v-model:error="tab.pagination.error"
              v-model:loading="tab.pagination.loading"
              class="withdrawal-records__loader"
              :error-text="t('withdraw.record.loadError')"
              :finished="tab.pagination.finished"
              :finished-text="
                tab.pagination.items.length
                  ? t('withdraw.record.noMoreRecords')
                  : ''
              "
              :immediate-check="false"
              :loading-text="t('withdraw.record.loading')"
              @load="tab.pagination.loadMore"
            >
              <div
                v-if="tab.pagination.items.length"
                class="withdrawal-records__list"
              >
                <article
                  v-for="withdrawal in tab.pagination.items"
                  :key="withdrawal.id"
                  class="withdrawal-records__record withdrawal-records__record--interactive"
                  role="button"
                  tabindex="0"
                  @click="openDetail(withdrawal)"
                  @keydown.enter.prevent="openDetail(withdrawal)"
                  @keydown.space.prevent="openDetail(withdrawal)"
                >
                  <header class="withdrawal-records__record-header">
                    <h2 class="withdrawal-records__record-title">
                      {{ t('withdraw.record.withdrawal') }}
                    </h2>
                    <strong
                      class="withdrawal-records__record-amount withdrawal-records__record-amount--expense"
                    >
                      −{{ formatWithdrawalMoney(withdrawal.amount) }}
                    </strong>
                  </header>
                  <time
                    class="withdrawal-records__record-time"
                    :datetime="withdrawal.createTime"
                  >
                    {{ formatDateTime(withdrawal.createTime) }}
                  </time>
                  <dl class="withdrawal-records__record-status">
                    <dt>{{ t('withdraw.record.status') }}</dt>
                    <dd>
                      {{ t(withdrawalStatusMessageKeys[withdrawal.status]) }}
                    </dd>
                  </dl>
                </article>
              </div>
              <van-empty
                v-else-if="
                  tab.pagination.finished &&
                  !tab.pagination.loading &&
                  !tab.pagination.error
                "
                class="withdrawal-records__empty"
                :description="t('withdraw.record.noWithdrawalRecords')"
                image="search"
              />
            </van-list>
          </van-pull-refresh>
        </section>
      </van-tab>
    </van-tabs>
    <van-dialog
      v-model:show="detailOpen"
      :confirm-button-text="t('withdraw.record.close')"
      :title="t('withdraw.record.detailTitle')"
    >
      <div class="withdrawal-records__detail">
        <van-loading v-if="detailLoading" vertical>
          {{ t('withdraw.record.loading') }}
        </van-loading>
        <div v-else-if="detailError" class="withdrawal-records__detail-error">
          <p>{{ t('withdraw.record.detailError') }}</p>
          <van-button size="small" type="primary" @click="loadDetail">
            {{ t('withdraw.record.retry') }}
          </van-button>
        </div>
        <template v-else-if="withdrawalDetail">
          <dl class="withdrawal-records__detail-list">
            <div>
              <dt>ID</dt>
              <dd>{{ withdrawalDetail.id }}</dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.status') }}</dt>
              <dd>
                {{ t(withdrawalStatusMessageKeys[withdrawalDetail.status]) }}
              </dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.bank') }}</dt>
              <dd>{{ withdrawalDetail.bankName }}</dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.account') }}</dt>
              <dd>
                {{ withdrawalDetail.accountNumber }} ·
                {{ withdrawalDetail.accountHolder }}
              </dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.amount') }}</dt>
              <dd>{{ formatWithdrawalMoney(withdrawalDetail.amount) }}</dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.fee') }}</dt>
              <dd>{{ formatWithdrawalMoney(withdrawalDetail.fee) }}</dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.netAmount') }}</dt>
              <dd>{{ formatWithdrawalMoney(withdrawalDetail.netAmount) }}</dd>
            </div>
            <div>
              <dt>{{ t('withdraw.record.appliedAt') }}</dt>
              <dd>{{ formatDateTime(withdrawalDetail.createTime) }}</dd>
            </div>
            <div v-if="withdrawalDetail.reviewTime">
              <dt>{{ t('withdraw.record.reviewedAt') }}</dt>
              <dd>{{ formatDateTime(withdrawalDetail.reviewTime) }}</dd>
            </div>
            <div v-if="withdrawalDetail.paidTime">
              <dt>{{ t('withdraw.record.paidAt') }}</dt>
              <dd>{{ formatDateTime(withdrawalDetail.paidTime) }}</dd>
            </div>
            <div v-if="withdrawalDetail.rejectionReason">
              <dt>{{ t('withdraw.record.rejectionReason') }}</dt>
              <dd>{{ withdrawalDetail.rejectionReason }}</dd>
            </div>
          </dl>
          <p
            v-if="isWithdrawalProcessing(withdrawalDetail.status)"
            class="withdrawal-records__detail-notice"
          >
            {{ t('withdraw.record.processingNotice') }}
          </p>
          <p
            v-if="withdrawalDetail.status === 'REJECTED'"
            class="withdrawal-records__detail-notice"
          >
            {{
              t('withdraw.record.rejectedNotice', {
                amount: formatWithdrawalMoney(withdrawalDetail.amount),
              })
            }}
          </p>
          <p
            v-if="withdrawalDetail.status === 'TRANSFER_FAILED'"
            class="withdrawal-records__detail-notice"
          >
            {{
              t('withdraw.record.transferFailedNotice', {
                amount: formatWithdrawalMoney(withdrawalDetail.amount),
              })
            }}
          </p>
        </template>
      </div>
    </van-dialog>
  </main>
</template>

<style scoped lang="scss">
.withdrawal-records-page {
  overflow-x: clip;
}

.withdrawal-records {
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
    grid-template-columns: repeat(5, minmax(0, 1fr));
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

  &__record-amount {
    font-size: 18px;
    font-variant-numeric: tabular-nums;
    line-height: 22px;
    text-align: right;
    white-space: nowrap;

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
  .withdrawal-records {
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
