<script setup lang="ts">
import type { ProductOrder } from '#/api/core';

import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { getProductOrderPage } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { formatNairaString } from '#/utils/money';

const { locale, t } = useI18n();
const HISTORY_PAGE_SIZE = 100;
const loadFailed = ref(false);
const loading = ref(true);
const orders = ref<ProductOrder[]>([]);
const totalEarnings = computed(() => sumAmounts(orders.value));

onMounted(() => void loadOrders());

async function loadOrders() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const loaded: ProductOrder[] = [];
    let currentPage = 1;
    let totalPage = 1;
    do {
      const page = await getProductOrderPage({
        currentPage,
        pageSize: HISTORY_PAGE_SIZE,
      });
      loaded.push(...page.list);
      totalPage = page.totalPage;
      currentPage += 1;
    } while (currentPage <= totalPage);
    orders.value = loaded;
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function formatMoney(value: string) {
  return formatNairaString(value, locale.value);
}

function formatUtc(value: string) {
  const formatted = new Intl.DateTimeFormat(locale.value, {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'UTC',
  }).format(new Date(value));
  return `${formatted} UTC`;
}

function statusLabel(order: ProductOrder) {
  return t(
    order.status === 'IN_PROGRESS'
      ? 'market.productOrders.inProgress'
      : 'market.productOrders.expired',
  );
}

function sumAmounts(values: ProductOrder[]) {
  let total = 0n;
  for (const order of values) {
    const [integer = '0', fraction = ''] = order.earnedAmount.split('.');
    total += BigInt(integer) * 100n + BigInt(fraction.padEnd(2, '0'));
  }
  const integer = total / 100n;
  const fraction = String(total % 100n).padStart(2, '0');
  return `${integer}.${fraction}`;
}
</script>

<template>
  <main class="mobile-page product-orders-page">
    <NavBar left-arrow :title="t('market.productOrders.title')" />

    <section
      class="product-orders-page__summary"
      :aria-label="t('market.productOrders.totalEarnings')"
    >
      <div>
        <span class="product-orders-page__summary-label">
          {{ t('market.productOrders.totalEarnings') }}
        </span>
        <strong class="product-orders-page__summary-value">
          {{ formatMoney(totalEarnings) }}
        </strong>
      </div>
      <span class="product-orders-page__signal" aria-hidden="true">
        <i></i><i></i><i></i><i></i>
      </span>
    </section>

    <section v-if="loading" class="product-orders-page__state">
      <van-loading vertical>{{ t('market.loading') }}</van-loading>
    </section>
    <section v-else-if="loadFailed" class="product-orders-page__state">
      <van-empty :description="t('market.loadFailed')">
        <van-button size="small" type="primary" @click="loadOrders">
          {{ t('market.retry') }}
        </van-button>
      </van-empty>
    </section>
    <section v-else-if="orders.length === 0" class="product-orders-page__state">
      <van-empty :description="t('market.productOrders.empty')" />
    </section>
    <section v-else class="product-orders-page__records">
      <article
        v-for="order in orders"
        :key="order.id"
        class="product-orders-page__order"
      >
        <header class="product-orders-page__order-header">
          <div>
            <span class="product-orders-page__order-label">
              {{ t('market.productOrders.orderNumber') }}
            </span>
            <strong class="product-orders-page__order-number">
              {{ order.orderNo }}
            </strong>
          </div>
          <span
            class="product-orders-page__status"
            :class="{
              'product-orders-page__status--expired':
                order.status === 'EXPIRED',
            }"
          >
            <span aria-hidden="true"></span>
            {{ statusLabel(order) }}
          </span>
        </header>

        <div class="product-orders-page__product">
          <figure class="product-orders-page__product-art">
            <img :src="order.product.imageUrl" :alt="order.product.name" />
          </figure>
          <div class="product-orders-page__product-info">
            <span class="product-orders-page__product-index">
              {{ t('market.productLevel') }}
              {{ String(order.product.level).padStart(2, '0') }}
            </span>
            <h1 class="product-orders-page__product-title">
              {{ order.product.name }}
            </h1>
            <dl class="product-orders-page__schedule">
              <div>
                <dt>{{ t('market.productOrders.startedAt') }}</dt>
                <dd>{{ formatUtc(order.startTime) }}</dd>
              </div>
              <div>
                <dt>{{ t('market.productOrders.endsAt') }}</dt>
                <dd>{{ formatUtc(order.endTime) }}</dd>
              </div>
            </dl>
          </div>
        </div>

        <dl class="product-orders-page__figures">
          <div>
            <dt>{{ t('market.productOrders.principal') }}</dt>
            <dd>{{ formatMoney(order.amount) }}</dd>
          </div>
          <div>
            <dt>{{ t('market.productOrders.earnings') }}</dt>
            <dd>{{ formatMoney(order.earnedAmount) }}</dd>
          </div>
        </dl>
      </article>
    </section>
  </main>
</template>

<style scoped lang="scss">
.product-orders-page {
  min-height: 100dvh;
  padding-bottom: 20px;
  background: var(--color-canvas);

  &__summary {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 88px;
    padding: 14px 16px;
    margin: 12px;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 6px;

    &::before {
      position: absolute;
      top: 0;
      left: 0;
      width: 4px;
      height: 100%;
      content: '';
      background: var(--color-info);
    }
  }

  &__summary-label,
  &__summary-value {
    display: block;
  }

  &__summary-label {
    margin-bottom: 4px;
    font-size: 15px;
    line-height: 1.3;
    color: var(--color-text-2);
  }

  &__summary-value {
    font-size: 32px;
    font-weight: 800;
    line-height: 1.1;
    color: var(--color-info);
  }

  &__signal {
    display: flex;
    gap: 4px;
    align-items: end;
    height: 28px;

    i {
      display: block;
      width: 4px;
      background: var(--color-info);
      border-radius: 1px;
      opacity: 0.32;

      &:nth-child(1) {
        height: 7px;
      }

      &:nth-child(2) {
        height: 13px;
      }

      &:nth-child(3) {
        height: 20px;
      }

      &:nth-child(4) {
        height: 28px;
        opacity: 0.84;
      }
    }
  }

  &__state {
    display: grid;
    place-items: center;
    min-height: 260px;
    padding: 20px 12px;
  }

  &__records {
    display: grid;
    gap: 12px;
    padding: 0 12px;
  }

  &__order {
    position: relative;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 6px;

    &::after {
      position: absolute;
      right: 0;
      bottom: 0;
      width: 24px;
      height: 24px;
      pointer-events: none;
      content: '';
      border-right: 2px solid rgb(103 214 197 / 52%);
      border-bottom: 2px solid rgb(103 214 197 / 52%);
    }
  }

  &__order-header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    min-height: 60px;
    padding: 10px 13px;
    background: var(--color-nav);
    border-bottom: 1px solid rgb(103 214 197 / 14%);
  }

  &__order-label,
  &__order-number {
    display: block;
  }

  &__order-label {
    margin-bottom: 3px;
    font-size: 13px;
    line-height: 1.2;
    color: var(--color-text-2);
  }

  &__order-number {
    font-size: 16px;
    font-weight: 700;
    line-height: 1.25;
    overflow-wrap: anywhere;
  }

  &__status {
    display: flex;
    flex: 0 0 auto;
    gap: 7px;
    align-items: center;
    padding: 5px 8px;
    font-size: 13px;
    font-weight: 700;
    line-height: 1.2;
    color: var(--color-info);
    background: rgb(103 214 197 / 8%);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 4px;

    span {
      width: 6px;
      height: 6px;
      background: currentcolor;
      border-radius: 50%;
      box-shadow: 0 0 0 3px rgb(103 214 197 / 10%);
    }

    &--expired {
      color: var(--color-text-2);
      background: rgb(128 128 128 / 8%);
      border-color: rgb(128 128 128 / 18%);
    }
  }

  &__product {
    display: grid;
    grid-template-columns: 104px minmax(0, 1fr);
    gap: 12px;
    padding: 11px 13px;
  }

  &__product-art {
    display: grid;
    place-items: center;
    width: 104px;
    height: 104px;
    margin: 0;
    overflow: hidden;
    background: #070812;
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 4px;

    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  &__product-info {
    min-width: 0;
  }

  &__product-index {
    display: inline-block;
    margin-bottom: 3px;
    font-size: 13px;
    font-weight: 750;
    line-height: 1.2;
    color: var(--color-info);
  }

  &__product-title {
    margin: 0 0 7px;
    font-size: 24px;
    font-weight: 750;
    line-height: 1.2;
    overflow-wrap: anywhere;
  }

  &__schedule {
    display: grid;
    gap: 5px;
    margin: 0;

    div {
      min-width: 0;
    }

    dt {
      margin-bottom: 1px;
      font-size: 13px;
      line-height: 1.2;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-size: 14px;
      font-weight: 650;
      line-height: 1.3;
      overflow-wrap: anywhere;
    }
  }

  &__figures {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    margin: 0;
    background: rgb(13 15 53 / 22%);
    border-top: 1px solid rgb(103 214 197 / 14%);

    div {
      min-width: 0;
      padding: 10px 13px;

      &:first-child {
        border-right: 1px solid rgb(103 214 197 / 14%);
      }
    }

    dt {
      margin-bottom: 3px;
      font-size: 13px;
      line-height: 1.2;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-size: 21px;
      font-weight: 800;
      line-height: 1.2;
      color: var(--color-info);
      overflow-wrap: anywhere;
    }
  }
}

@media (max-width: 359px) {
  .product-orders-page {
    &__product {
      grid-template-columns: 92px minmax(0, 1fr);
      gap: 10px;
      padding: 10px 12px;
    }

    &__product-art {
      width: 92px;
      height: 92px;
    }

    &__order-header {
      padding-right: 12px;
      padding-left: 12px;
    }
  }
}
</style>
