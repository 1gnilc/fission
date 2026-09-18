<script setup lang="ts">
import type { FinanceApi } from '#/api/core';

import { onMounted, reactive } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getCustomerLedgerPage } from '#/api/core';
import { usePagination } from '#/composables/pagination';
import { formatNairaString, formatWholeNairaString } from '#/utils/money';

import { ledgerTypeMessageKeys } from '../message-keys';

/** 客户余额流水记录页的嵌入展示选项。 */
defineProps<{
  /** 是否嵌入资金页面展示；省略时使用独立页面。 */
  embedded?: boolean;
}>();
const { locale, t } = useI18n();
const pagination = reactive(
  usePagination({
    pageSize: 10,
    loadPage: ({ currentPage, pageSize }) =>
      getCustomerLedgerPage({ currentPage, pageSize }),
  }),
);
function formatMoney(amount: string) {
  return formatNairaString(amount, locale.value);
}
function formatSignedAmount(entry: FinanceApi.LedgerEntry) {
  const sign = entry.direction === 'INCOME' ? '+' : '−';
  const amount =
    entry.type === 'WITHDRAWAL_HOLD' || entry.type === 'WITHDRAWAL_RELEASE'
      ? formatWholeNairaString(entry.amount, locale.value)
      : formatMoney(entry.amount);
  return `${sign}${amount}`;
}
onMounted(() => void pagination.loadMore());
</script>

<template>
  <section
    class="ledger-records"
    :class="{ 'ledger-records--embedded': embedded }"
  >
    <section
      class="ledger-records__panel"
      :aria-label="t('ledger.balanceDetails')"
    >
      <van-pull-refresh
        v-model="pagination.refreshing"
        class="ledger-records__refresh"
        :disabled="pagination.loading"
        :success-text="t('ledger.refreshSuccess')"
        @refresh="pagination.refresh"
      >
        <van-list
          v-model:error="pagination.error"
          v-model:loading="pagination.loading"
          class="ledger-records__loader"
          :error-text="t('ledger.loadError')"
          :finished="pagination.finished"
          :finished-text="
            pagination.items.length ? t('ledger.noMoreRecords') : ''
          "
          :immediate-check="false"
          :loading-text="t('ledger.loading')"
          @load="pagination.loadMore"
        >
          <div v-if="pagination.items.length" class="ledger-records__list">
            <article
              v-for="(entry, index) in pagination.items"
              :key="`ledger-${entry.createTime}-${entry.type}-${index}`"
              class="ledger-records__record"
            >
              <header class="ledger-records__record-header">
                <h2 class="ledger-records__record-title">
                  {{ t(ledgerTypeMessageKeys[entry.type]) }}
                </h2>
                <strong
                  class="ledger-records__record-amount"
                  :class="
                    entry.direction === 'INCOME'
                      ? 'ledger-records__record-amount--income'
                      : 'ledger-records__record-amount--expense'
                  "
                >
                  {{ formatSignedAmount(entry) }}
                </strong>
              </header>
              <time
                class="ledger-records__record-time"
                :datetime="entry.createTime"
              >
                {{ formatDateTime(entry.createTime) }}
              </time>
              <dl class="ledger-records__record-balance">
                <dt>{{ t('ledger.balanceAfter') }}</dt>
                <dd>{{ formatMoney(entry.balanceAfter) }}</dd>
              </dl>
            </article>
          </div>
          <van-empty
            v-else-if="
              pagination.finished && !pagination.loading && !pagination.error
            "
            class="ledger-records__empty"
            :description="t('ledger.noBalanceRecords')"
            image="search"
          />
        </van-list>
      </van-pull-refresh>
    </section>
  </section>
</template>

<style scoped lang="scss">
.ledger-records {
  min-height: calc(100dvh - var(--van-nav-bar-height));

  &--embedded {
    min-height: 0;
  }

  &__panel {
    min-height: calc(100dvh - var(--van-nav-bar-height));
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
