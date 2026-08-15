<script setup lang="ts">
import type { ProductLedgerEntry, ProductLedgerType } from '#/api/core';

import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

import { getProductLedgerEntryPage } from '#/api/core';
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

function formatUtc(value: string) {
  const formatted = new Intl.DateTimeFormat(locale.value, {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'UTC',
  }).format(new Date(value));
  return `${formatted} UTC`;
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
      <van-empty :description="t('market.loadFailed')">
        <van-button size="small" type="primary" @click="loadLedger">
          {{ t('market.retry') }}
        </van-button>
      </van-empty>
    </section>
    <section
      v-else-if="entries.length === 0"
      class="product-ledger-page__state"
    >
      <van-empty :description="t('market.productLedger.empty')" />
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
        <span class="product-ledger-page__marker" aria-hidden="true"></span>
        <div class="product-ledger-page__entry-card">
          <header class="product-ledger-page__entry-header">
            <div>
              <span class="product-ledger-page__entry-type">
                {{ entryLabel(entry.type) }}
              </span>
              <time class="product-ledger-page__entry-time">
                {{ formatUtc(entry.createTime) }}
              </time>
            </div>
            <strong class="product-ledger-page__amount">
              {{ formatAmount(entry) }}
            </strong>
          </header>
          <dl class="product-ledger-page__product">
            <dt>{{ entry.product.name }}</dt>
            <dd>
              {{ t('market.productLevel') }}
              {{ String(entry.level).padStart(2, '0') }}
            </dd>
          </dl>
        </div>
      </article>
    </section>
  </main>
</template>

<style scoped lang="scss">
.product-ledger-page {
  min-height: 100dvh;
  padding-bottom: 20px;
  background: var(--color-canvas);

  &__state {
    display: grid;
    place-items: center;
    min-height: 280px;
    padding: 20px 12px;
  }

  &__timeline {
    position: relative;
    display: grid;
    gap: 8px;
    padding: 12px 12px 16px 30px;

    &::before {
      position: absolute;
      top: 12px;
      bottom: 16px;
      left: 17px;
      width: 1px;
      content: '';
      background: rgb(103 214 197 / 24%);
    }
  }

  &__entry {
    position: relative;

    &--transfer-out {
      --entry-color: var(--color-danger);
    }

    &--earning {
      --entry-color: var(--color-info);
    }

    &--transfer-in {
      --entry-color: var(--color-warning);
    }
  }

  &__marker {
    position: absolute;
    top: 17px;
    left: -19px;
    z-index: 1;
    width: 9px;
    height: 9px;
    background: var(--entry-color);
    border: 2px solid var(--color-canvas);
    border-radius: 50%;
    box-shadow: 0 0 0 3px
      color-mix(in srgb, var(--entry-color) 18%, transparent);
  }

  &__entry-card {
    position: relative;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(255 255 255 / 9%);
    border-radius: 6px;

    &::before {
      position: absolute;
      top: 0;
      left: 0;
      width: 3px;
      height: 100%;
      content: '';
      background: var(--entry-color);
    }
  }

  &__entry-header {
    display: flex;
    gap: 10px;
    align-items: flex-start;
    justify-content: space-between;
    padding: 10px 12px 8px 14px;
  }

  &__entry-type,
  &__entry-time {
    display: block;
  }

  &__entry-type {
    margin-bottom: 3px;
    font-size: 16px;
    font-weight: 750;
    line-height: 1.25;
  }

  &__entry-time {
    font-size: 13px;
    line-height: 1.3;
    color: var(--color-text-2);
  }

  &__amount {
    flex: 0 0 auto;
    font-size: 20px;
    font-weight: 800;
    line-height: 1.25;
    color: var(--entry-color);
  }

  &__product {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 6px 12px 6px 14px;
    margin: 0;
    background: rgb(13 15 53 / 18%);
    border-top: 1px solid rgb(255 255 255 / 7%);

    dt {
      min-width: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 13px;
      color: var(--color-text-2);
      white-space: nowrap;
    }

    dd {
      flex: 0 0 auto;
      padding: 3px 7px;
      margin: 0 0 0 10px;
      font-size: 13px;
      font-weight: 800;
      color: var(--color-info);
      background: rgb(103 214 197 / 8%);
      border: 1px solid rgb(103 214 197 / 18%);
      border-radius: 3px;
    }
  }
}

@media (max-width: 359px) {
  .product-ledger-page__entry-header {
    gap: 8px;
    padding-right: 11px;
  }
}
</style>
