<script setup lang="ts">
import type { ProductLedgerEntry, ProductLedgerType } from '#/api/core';

import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

import { formatDateTime } from '@vben/utils';

import { getProductLedgerEntryPage } from '#/api/core';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { formatNairaString } from '#/utils/money';

const HISTORY_PAGE_SIZE = 100;
const entries = ref<ProductLedgerEntry[]>([]);
const { locale, t } = useI18n();
const loadFailed = ref(false);
const loading = ref(true);
const route = useRoute();

onMounted(() => void loadLedger());

async function loadLedger() {
  loading.value = true;
  loadFailed.value = false;
  const productId = route.query.productId;
  try {
    const loaded: ProductLedgerEntry[] = [];
    let currentPage = 1;
    let totalPage = 1;
    do {
      const page = await getProductLedgerEntryPage({
        currentPage,
        pageSize: HISTORY_PAGE_SIZE,
        ...(typeof productId === 'string' ? { productId } : {}),
      });
      loaded.push(...page.list);
      totalPage = page.totalPage;
      currentPage += 1;
    } while (currentPage <= totalPage);
    entries.value = loaded;
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function formatAmount(entry: ProductLedgerEntry) {
  const sign = entry.type === 'TRANSFER_OUT' ? '−' : '+';
  return `${sign}${formatNairaString(entry.amount, locale.value)}`;
}

function entryLabel(type: ProductLedgerType) {
  const key: Record<ProductLedgerType, string> = {
    EARNING: 'market.productLedger.earning',
    TRANSFER_IN: 'market.productLedger.transferIn',
    TRANSFER_OUT: 'market.productLedger.transferOut',
  };
  return t(key[type]);
}

function entryModifier(type: ProductLedgerType) {
  return type.toLowerCase().replace('_', '-');
}
</script>

<template>
  <main class="mobile-page product-ledger-page">
    <NavBar left-arrow :title="t('market.productLedger.title')" />

    <section v-if="loading" class="product-ledger-page__state">
      <van-loading vertical>{{ t('market.loading') }}</van-loading>
    </section>
    <section v-else-if="loadFailed" class="product-ledger-page__state">
      <EmptyState :description="t('market.loadFailed')">
        <van-button size="small" type="primary" @click="loadLedger">
          {{ t('market.retry') }}
        </van-button>
      </EmptyState>
    </section>
    <section
      v-else-if="entries.length === 0"
      class="product-ledger-page__state"
    >
      <EmptyState :description="t('market.productLedger.empty')" />
    </section>
    <section
      v-else
      class="product-ledger-page__timeline"
      :aria-label="t('market.productLedger.title')"
    >
      <article
        v-for="entry in entries"
        :key="entry.id"
        class="product-ledger-page__entry"
        :class="`product-ledger-page__entry--${entryModifier(entry.type)}`"
      >
        <span class="product-ledger-page__icon" aria-hidden="true">
          <van-icon
            :name="entry.type === 'TRANSFER_OUT' ? 'upgrade' : 'down'"
          />
        </span>
        <div class="product-ledger-page__entry-card">
          <header class="product-ledger-page__entry-header">
            <div>
              <span class="product-ledger-page__entry-type">
                {{ entryLabel(entry.type) }}
              </span>
            </div>
            <strong class="product-ledger-page__amount">
              {{ formatAmount(entry) }}
            </strong>
          </header>
          <time
            class="product-ledger-page__entry-time"
            :datetime="entry.createTime"
          >
            {{ formatDateTime(entry.createTime) }}
          </time>
          <dl class="product-ledger-page__product">
            <dt>{{ entry.product.name }}</dt>
            <dd>
              {{
                t('market.productLedger.orderReference', {
                  orderNo: entry.orderNo,
                })
              }}
            </dd>
          </dl>
        </div>
      </article>
    </section>
  </main>
</template>

<style scoped lang="scss">
.product-ledger-page {
  &__state {
    display: grid;
    place-items: center;
    min-height: 300px;
    padding: 32px var(--page-inset);
  }

  &__timeline {
    padding: 0 16px;
    margin: 16px var(--page-inset) max(24px, env(safe-area-inset-bottom));
    background: var(--color-recessed);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);
  }

  &__entry {
    --entry-color: var(--color-success);

    display: grid;
    grid-template-columns: 32px minmax(0, 1fr);
    gap: 12px;
    padding: 20px 0;

    & + & {
      border-top: 1px solid var(--color-edge);
    }

    &--transfer-out {
      --entry-color: var(--color-text);
    }
  }

  &__icon {
    display: grid;
    place-items: center;
    width: 32px;
    height: 34px;
    font-size: 18px;
    color: var(--color-text-2);
    background: var(--color-surface-soft);
    border-radius: var(--radius-button);
  }

  &__entry-card {
    min-width: 0;
  }

  &__entry-header {
    display: flex;
    flex-wrap: wrap;
    gap: 4px 10px;
    align-items: baseline;
    justify-content: space-between;
  }

  &__entry-type {
    font-size: 14px;
    font-weight: 500;
    line-height: 21px;
  }

  &__entry-time {
    display: block;
    margin-top: 5px;
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    line-height: 18px;
    color: var(--color-text-3);
  }

  &__amount {
    max-width: 100%;
    font-size: 17px;
    font-weight: 550;
    font-variant-numeric: tabular-nums;
    line-height: 24px;
    color: var(--entry-color);
    letter-spacing: -0.02em;
    overflow-wrap: anywhere;
  }

  &__product {
    display: flex;
    flex-wrap: wrap;
    gap: 2px 10px;
    margin: 6px 0 0;
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);

    dt {
      min-width: 0;
      overflow-wrap: anywhere;
    }

    dd {
      margin: 0;
    }
  }
}

@media (max-width: 359px) {
  .product-ledger-page {
    &__timeline {
      padding: 0 12px;
    }

    &__entry {
      grid-template-columns: 28px minmax(0, 1fr);
      gap: 10px;
    }

    &__icon {
      width: 28px;
      height: 30px;
      font-size: 16px;
    }
  }
}
</style>
