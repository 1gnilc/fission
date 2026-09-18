<script setup lang="ts">
import type {
  Product,
  ProductCustomerSummary,
  ProductOrderBalance,
  WorkConfig,
} from '#/api/core';

import { computed, onMounted, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { Decimal, hasAtMostDecimalPlaces } from '@vben/utils/decimal';

import {
  completeWork,
  getProductList,
  getProductSummaryList,
  getWorkConfig,
  purchaseProduct,
  transferProductEarnings,
} from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { weekdayMessageKeys } from '#/locales/message-keys';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';

/** 产品卡片的当前可执行动作状态，综合产品启用、订单、工作日和今日完成情况计算。 */
type ProductActionStatus =
  | 'available'
  | 'closed'
  | 'completed'
  | 'disabled'
  | 'ready';
/** 等待支付密码确认的产品购买或收益转出操作；确认后只执行该快照中的目标。 */
type PendingOperation =
  | {
      /** 待购买的产品 ID；仅 purchase 分支存在。 */
      productId: string;
      /** 操作判别值：transfer 为收益转出，purchase 为购买产品。 */
      type: 'purchase';
    }
  | {
      /** 待转出收益金额，NGN 十进制字符串，最多两位有效小数；仅 transfer 分支存在。 */
      amount: string;
      /** 待转出收益的订单 ID；仅 transfer 分支存在。 */
      orderId: string;
      /** 操作判别值：transfer 为收益转出，purchase 为购买产品。 */
      type: 'transfer';
    };

const EMPTY_SUMMARY: ProductCustomerSummary = {
  activeOrderId: null,
  earnedAmount: '0.00',
  earningBalance: '0.00',
  productId: '',
  withdrawableOrders: [],
  workCompletedToday: false,
  yesterdayEarnings: '0.00',
};

const { locale, t } = useI18n();
const auth = useAuthStore();
const loading = ref(true);
const loadFailed = ref(false);
const operationProductId = ref<string>();
const paymentPassword = ref('');
const pendingOperation = ref<PendingOperation>();
const products = ref<Product[]>([]);
const summaries = ref<ProductCustomerSummary[]>([]);
const showTransfer = ref(false);
const showPaymentPasswordDialog = ref(false);
const showPaymentKeyboard = ref(false);
const router = useRouter();
const selectedOrderId = ref('');
const selectedProduct = ref<Product>();
const submittingPassword = ref(false);
const transferAmount = ref('');
const workConfig = ref<WorkConfig>();

const summaryByProduct = computed(
  () => new Map(summaries.value.map((summary) => [summary.productId, summary])),
);

const selectedOrder = computed(() =>
  selectedSummary().withdrawableOrders.find(
    (order) => order.orderId === selectedOrderId.value,
  ),
);

onMounted(() => void loadMarket());

// 六位凭证触发已固定的操作快照；本地锁仅防重复触发，归属、密码和余额由 Server 校验。
watch(paymentPassword, async (value) => {
  if (value.length !== 6 || submittingPassword.value) return;
  const operation = pendingOperation.value;
  if (!operation) return;
  submittingPassword.value = true;
  try {
    if (operation.type === 'purchase') {
      await purchaseProduct(operation.productId, value);
      showToast({ message: t('market.purchaseSuccess'), type: 'success' });
    } else {
      await transferProductEarnings(operation.orderId, operation.amount, value);
      showToast({ message: t('market.transferSuccess'), type: 'success' });
      showTransfer.value = false;
    }
    closePaymentPassword();
    await Promise.all([loadSummaries(), auth.getUserInfo()]);
  } catch {
    paymentPassword.value = '';
  } finally {
    submittingPassword.value = false;
    operationProductId.value = undefined;
  }
});

function formatMoney(value: string) {
  return formatNairaString(value, locale.value);
}

function summaryFor(product: Product) {
  return summaryByProduct.value.get(product.id) ?? EMPTY_SUMMARY;
}

function selectedSummary() {
  return selectedProduct.value
    ? summaryFor(selectedProduct.value)
    : EMPTY_SUMMARY;
}

function getProductStatus(product: Product): ProductActionStatus {
  const summary = summaryFor(product);
  if (summary.activeOrderId) {
    if (summary.workCompletedToday) return 'completed';
    return workConfig.value?.workAllowed === false ? 'closed' : 'ready';
  }
  return product.status === 'DISABLED' ? 'disabled' : 'available';
}

function getActionLabel(product: Product) {
  const status = getProductStatus(product);
  if (status === 'ready') return t('market.startWork');
  if (status === 'completed') return t('market.workCompleted');
  if (status === 'closed') return t('market.workUnavailable');
  if (status === 'disabled') return t('market.disabled');
  return t('market.purchase');
}

async function loadMarket() {
  loading.value = true;
  loadFailed.value = false;
  try {
    products.value = await getProductList();
    if (auth.authenticated) await loadSummaries();
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function loadSummaries() {
  if (!auth.authenticated) {
    summaries.value = [];
    workConfig.value = undefined;
    return;
  }
  const [nextSummaries, nextWorkConfig] = await Promise.all([
    getProductSummaryList(),
    getWorkConfig(),
  ]);
  summaries.value = nextSummaries;
  workConfig.value = nextWorkConfig;
}

async function requireAuthentication() {
  if (auth.authenticated) return true;
  await router.push({
    name: 'login',
    query: { redirect: encodeURIComponent('/market') },
  });
  return false;
}

/** 已有订单优先按 Server 的工作状态领取收益；产品停售只阻止新购买，不中断既有订单。 */
async function onProductAction(product: Product) {
  if (!(await requireAuthentication())) return;
  const summary = summaryFor(product);
  if (summary.activeOrderId) {
    if (summary.workCompletedToday || workConfig.value?.workAllowed === false) {
      return;
    }
    operationProductId.value = product.id;
    try {
      await completeWork(summary.activeOrderId);
      showToast({ message: t('market.workSuccess'), type: 'success' });
      await loadSummaries();
    } finally {
      operationProductId.value = undefined;
    }
    return;
  }
  if (product.status === 'DISABLED') return;
  operationProductId.value = product.id;
  openPaymentPassword({ productId: product.id, type: 'purchase' });
}

async function openProductLedger(product: Product) {
  if (!(await requireAuthentication())) return;
  await router.push({
    name: 'market-product-ledger',
    query: { productId: product.id },
  });
}

async function openProductOrders() {
  await router.push({ name: 'market-product-orders' });
}

async function openTransfer(product: Product) {
  if (!(await requireAuthentication())) return;
  const orders = summaryFor(product).withdrawableOrders;
  if (orders.length === 0) {
    showToast({ message: t('market.insufficientBalance'), type: 'fail' });
    return;
  }
  selectedProduct.value = product;
  selectedOrderId.value = orders[0]?.orderId ?? '';
  transferAmount.value = '';
  showTransfer.value = true;
}

/** 仅预检选中订单的可转收益，并在输入凭证前固定订单和原金额字符串；不转出本金。 */
function confirmTransfer() {
  const order = selectedOrder.value;
  const amount = /^\d+(?:\.\d+)?$/u.test(transferAmount.value)
    ? new Decimal(transferAmount.value)
    : undefined;
  if (
    !order ||
    !amount ||
    !hasAtMostDecimalPlaces(amount) ||
    amount.lt('0.01') ||
    amount.gt(order.earningBalance)
  ) {
    showToast({ message: t('market.invalidTransferAmount'), type: 'fail' });
    return;
  }
  openPaymentPassword({
    amount: transferAmount.value,
    orderId: order.orderId,
    type: 'transfer',
  });
}

function openPaymentPassword(operation: PendingOperation) {
  pendingOperation.value = operation;
  paymentPassword.value = '';
  showPaymentPasswordDialog.value = true;
  showPaymentKeyboard.value = true;
}

function closePaymentPassword() {
  showPaymentPasswordDialog.value = false;
  showPaymentKeyboard.value = false;
  paymentPassword.value = '';
  pendingOperation.value = undefined;
  operationProductId.value = undefined;
}

function orderLabel(order: ProductOrderBalance) {
  return `${order.orderNo} · ${formatMoney(order.earningBalance)}`;
}

function formatWeekdays() {
  return (workConfig.value?.allowedWeekdays ?? [])
    .map((day) => t(weekdayMessageKeys[day]))
    .join(', ');
}
</script>

<template>
  <main class="mobile-page market-page">
    <NavBar locale :title="t('market.title')">
      <template #right>
        <button
          class="market-page__orders-button"
          type="button"
          :aria-label="t('market.productOrders.title')"
          :title="t('market.productOrders.title')"
          @click="openProductOrders"
        >
          <van-icon name="orders-o" aria-hidden="true" />
        </button>
      </template>
    </NavBar>

    <section v-if="loading" class="market-page__state">
      <van-loading vertical>{{ t('market.loading') }}</van-loading>
    </section>
    <section v-else-if="loadFailed" class="market-page__state">
      <van-empty :description="t('market.loadFailed')">
        <van-button size="small" type="primary" @click="loadMarket">
          {{ t('market.retry') }}
        </van-button>
      </van-empty>
    </section>
    <section v-else-if="products.length === 0" class="market-page__state">
      <van-empty :description="t('market.empty')" />
    </section>
    <section v-else class="market-page__plans" :aria-label="t('market.title')">
      <p v-if="workConfig" class="market-page__work-schedule">
        {{ t('market.allowedWeekdays', { days: formatWeekdays() }) }}
      </p>
      <article
        v-for="product in products"
        :key="product.id"
        class="market-page__plan"
      >
        <header class="market-page__product-header">
          <div class="market-page__product-identity">
            <span class="market-page__product-index">
              {{ String(product.level).padStart(2, '0') }}
            </span>
            <h2 class="market-page__product-title">
              {{ product.name }}
            </h2>
          </div>
          <span class="market-page__term">
            <span class="market-page__status-light" aria-hidden="true"></span>
            {{ product.periodDays }} {{ t('market.days') }}
          </span>
        </header>

        <div class="market-page__product-main">
          <figure class="market-page__product-art">
            <img :src="product.imageUrl" :alt="product.name" loading="lazy" />
          </figure>

          <div class="market-page__access">
            <p class="market-page__access-label">
              {{ t('market.productAmount') }}
            </p>
            <strong class="market-page__price">
              {{ formatMoney(product.amount) }}
            </strong>
            <button
              class="market-page__action"
              :class="{
                'market-page__action--working':
                  getProductStatus(product) === 'completed',
              }"
              type="button"
              :disabled="
                getProductStatus(product) === 'completed' ||
                getProductStatus(product) === 'closed' ||
                getProductStatus(product) === 'disabled' ||
                operationProductId === product.id
              "
              @click="onProductAction(product)"
            >
              <van-loading
                v-if="operationProductId === product.id"
                color="currentColor"
                size="18"
              />
              <van-icon
                v-else
                :name="
                  getProductStatus(product) === 'completed'
                    ? 'checked'
                    : 'play-circle-o'
                "
                aria-hidden="true"
              />
              <span>{{ getActionLabel(product) }}</span>
            </button>
          </div>
        </div>

        <dl class="market-page__stats">
          <div class="market-page__stat">
            <dt>{{ t('market.balance') }}</dt>
            <dd>{{ formatMoney(summaryFor(product).earningBalance) }}</dd>
          </div>
          <div class="market-page__stat">
            <dt>{{ t('market.yesterdayEarnings') }}</dt>
            <dd>{{ formatMoney(summaryFor(product).yesterdayEarnings) }}</dd>
          </div>
          <div class="market-page__stat">
            <dt>{{ t('market.totalEarnings') }}</dt>
            <dd>{{ formatMoney(summaryFor(product).earnedAmount) }}</dd>
          </div>
        </dl>

        <footer class="market-page__utilities">
          <button
            class="market-page__utility"
            type="button"
            @click="openProductLedger(product)"
          >
            <van-icon name="balance-list-o" aria-hidden="true" />
            <span>{{ t('market.productLedger.title') }}</span>
          </button>
          <button
            class="market-page__utility"
            type="button"
            @click="openTransfer(product)"
          >
            <van-icon name="exchange" aria-hidden="true" />
            <span>{{ t('market.transferOut') }}</span>
          </button>
        </footer>
      </article>
    </section>
  </main>

  <van-popup
    v-model:show="showTransfer"
    class="market-page__sheet"
    closeable
    position="bottom"
    round
    safe-area-inset-bottom
  >
    <section v-if="selectedProduct" class="market-page__sheet-content">
      <h2 class="market-page__sheet-title">
        {{ t('market.transferTitle') }}
      </h2>
      <div class="market-page__transfer-balance">
        <span>{{ t('market.availableBalance') }}</span>
        <strong>{{ formatMoney(selectedSummary().earningBalance) }}</strong>
      </div>
      <fieldset class="market-page__order-options">
        <legend>{{ t('market.selectOrder') }}</legend>
        <label
          v-for="order in selectedSummary().withdrawableOrders"
          :key="order.orderId"
          class="market-page__order-option"
        >
          <input
            v-model="selectedOrderId"
            type="radio"
            name="market-transfer-order"
            :value="order.orderId"
          />
          <span>{{ orderLabel(order) }}</span>
        </label>
      </fieldset>
      <label class="market-page__transfer-label" for="market-transfer-amount">
        {{ t('market.transferAmount') }}
      </label>
      <div class="market-page__amount-field">
        <span class="market-page__amount-currency" aria-hidden="true">₦</span>
        <input
          id="market-transfer-amount"
          v-model="transferAmount"
          class="market-page__amount-input"
          autocomplete="off"
          inputmode="decimal"
          name="transferAmount"
          type="text"
        />
      </div>
      <div class="market-page__sheet-actions">
        <van-button block @click="showTransfer = false">
          {{ t('market.cancel') }}
        </van-button>
        <van-button block type="primary" @click="confirmTransfer">
          {{ t('market.confirm') }}
        </van-button>
      </div>
    </section>
  </van-popup>

  <van-dialog
    v-model:show="showPaymentPasswordDialog"
    class="market-page__verification-dialog"
    :cancel-button-text="t('market.cancel')"
    show-cancel-button
    :show-confirm-button="false"
    :title="t('market.paymentPassword')"
    @cancel="closePaymentPassword"
  >
    <div class="market-page__verification">
      <p>{{ t('market.paymentPasswordPrompt') }}</p>
      <div
        class="market-page__pin-control"
        role="button"
        tabindex="0"
        :aria-label="`${t('market.paymentPassword')} ${paymentPassword.length}/6`"
        @click="showPaymentKeyboard = true"
        @keydown.enter.prevent="showPaymentKeyboard = true"
        @keydown.space.prevent="showPaymentKeyboard = true"
      >
        <van-password-input
          :focused="showPaymentKeyboard"
          :value="paymentPassword"
          @focus="showPaymentKeyboard = true"
        />
      </div>
    </div>
  </van-dialog>

  <van-number-keyboard
    v-model="paymentPassword"
    :maxlength="6"
    :show="showPaymentPasswordDialog && showPaymentKeyboard"
    :title="t('market.paymentPassword')"
    :z-index="2100"
    @blur="showPaymentKeyboard = false"
  />
</template>

<style scoped lang="scss">
.market-page {
  min-height: 100dvh;
  padding-bottom: 12px;
  background: var(--color-canvas);

  &__orders-button {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    margin-right: -12px;
    font-size: 23px;
    color: var(--color-primary);
    cursor: pointer;
    background: transparent;
    border: 0;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__plans {
    display: grid;
    gap: 12px;
    padding: 12px;
  }

  &__work-schedule {
    padding: 10px 12px;
    margin: 0;
    font-size: 13px;
    color: var(--color-text-2);
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 6px;
  }

  &__plan {
    position: relative;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(103 214 197 / 24%);
    border-radius: 6px;
    box-shadow: 0 12px 28px rgb(5 6 27 / 18%);

    &::after {
      position: absolute;
      right: 0;
      bottom: 0;
      width: 24px;
      height: 24px;
      pointer-events: none;
      content: '';
      border-right: 2px solid rgb(103 214 197 / 48%);
      border-bottom: 2px solid rgb(103 214 197 / 48%);
    }
  }

  &__state {
    display: grid;
    place-items: center;
    min-height: 280px;
    padding: 24px 12px;
  }

  &__product-header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    min-height: 48px;
    padding: 8px 12px;
    background: var(--color-nav);
    border-bottom: 1px solid rgb(103 214 197 / 16%);
  }

  &__product-identity {
    display: flex;
    gap: 10px;
    align-items: center;
    min-width: 0;
  }

  &__product-index {
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 30px;
    height: 30px;
    font-size: 13px;
    font-weight: 800;
    color: var(--color-info);
    background: rgb(103 214 197 / 10%);
    border: 1px solid rgb(103 214 197 / 38%);
    border-radius: 4px;
  }

  &__product-title {
    min-width: 0;
    margin: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 18px;
    font-weight: 750;
    line-height: 1.25;
    white-space: nowrap;
  }

  &__term {
    display: flex;
    flex: 0 0 auto;
    gap: 7px;
    align-items: center;
    padding: 5px 8px;
    font-size: 13px;
    font-weight: 650;
    line-height: 1.2;
    color: var(--color-text-2);
    background: rgb(103 214 197 / 7%);
    border: 1px solid rgb(103 214 197 / 18%);
    border-radius: 4px;
  }

  &__status-light {
    width: 6px;
    height: 6px;
    background: var(--color-info);
    border-radius: 50%;
    box-shadow: 0 0 0 3px rgb(103 214 197 / 12%);
  }

  &__product-main {
    display: grid;
    grid-template-columns: 108px minmax(0, 1fr);
    gap: 12px;
    align-items: center;
    padding: 12px;
  }

  &__product-art {
    display: grid;
    place-items: center;
    width: 108px;
    height: 108px;
    margin: 0;
    overflow: hidden;
    background: #070812;
    border: 1px solid rgb(103 214 197 / 24%);
    border-radius: 4px;

    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  &__access {
    min-width: 0;
  }

  &__access-label {
    margin: 0 0 3px;
    font-size: 14px;
    line-height: 1.25;
    color: var(--color-text-2);
  }

  &__price {
    display: block;
    margin-bottom: 10px;
    font-size: 28px;
    font-weight: 800;
    line-height: 1.15;
    color: var(--color-info);
    overflow-wrap: anywhere;
  }

  &__action {
    display: flex;
    gap: 7px;
    align-items: center;
    justify-content: center;
    width: 100%;
    min-height: 40px;
    padding: 6px 10px;
    font-size: 16px;
    font-weight: 750;
    line-height: 1.2;
    color: var(--color-on-primary);
    cursor: pointer;
    background: var(--color-primary);
    border: 1px solid rgb(255 255 255 / 14%);
    border-radius: 4px;

    .van-icon {
      flex: 0 0 auto;
      font-size: 18px;
    }

    &--working {
      color: var(--color-on-status);
      cursor: default;
      background: var(--color-success);
      opacity: 1;
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__stats {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    margin: 0 12px;
    overflow: hidden;
    background: rgb(13 15 53 / 22%);
    border: 1px solid rgb(103 214 197 / 14%);
    border-radius: 4px;
  }

  &__stat {
    min-width: 0;
    padding: 8px;
    text-align: center;
    border-right: 1px solid rgb(103 214 197 / 12%);

    &:last-child {
      border-right: 0;
    }

    dt {
      min-height: 28px;
      margin: 0 0 3px;
      font-size: 13px;
      line-height: 1.3;
      color: var(--color-text-2);
      overflow-wrap: anywhere;
    }

    dd {
      margin: 0;
      font-size: 16px;
      font-weight: 750;
      line-height: 1.2;
      color: var(--color-text);
    }
  }

  &__utilities {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
    padding: 8px 12px 10px;
  }

  &__utility {
    display: flex;
    gap: 7px;
    align-items: center;
    justify-content: center;
    min-width: 0;
    min-height: 36px;
    padding: 5px 8px;
    font-size: 14px;
    font-weight: 650;
    line-height: 1.2;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 1px solid rgb(103 214 197 / 18%);
    border-radius: 4px;

    .van-icon {
      flex: 0 0 auto;
      font-size: 17px;
      color: var(--color-info);
    }

    span {
      min-width: 0;
      overflow-wrap: anywhere;
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__sheet {
    width: min(100%, var(--mobile-page-width));
    max-height: 82dvh;
    overflow-y: auto;
    background: var(--color-surface);
  }

  &__sheet-content {
    min-height: 280px;
    padding: 20px 16px 22px;
  }

  &__sheet-title {
    padding-right: 32px;
    margin: 0;
    font-size: 22px;
    font-weight: 700;
    line-height: 1.3;
  }

  &__transfer-balance {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 13px;
    margin-top: 18px;
    background: var(--color-nav);
    border-radius: var(--radius-field);

    span {
      font-size: 14px;
      color: var(--color-text-2);
    }

    strong {
      font-size: 22px;
      color: var(--color-warning);
    }
  }

  &__transfer-label {
    display: block;
    margin: 18px 0 8px;
    font-size: 14px;
    font-weight: 700;
  }

  &__order-options {
    display: grid;
    gap: 8px;
    padding: 0;
    margin: 18px 0 0;
    border: 0;

    legend {
      margin-bottom: 8px;
      font-size: 14px;
      font-weight: 700;
    }
  }

  &__order-option {
    display: flex;
    gap: 10px;
    align-items: center;
    min-height: 42px;
    padding: 8px 10px;
    color: var(--color-field-text);
    cursor: pointer;
    background: var(--color-field);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-field);

    input {
      width: 18px;
      height: 18px;
      margin: 0;
      accent-color: var(--color-primary);
    }

    span {
      min-width: 0;
      font-size: 14px;
      overflow-wrap: anywhere;
    }
  }

  &__amount-field {
    display: flex;
    align-items: center;
    min-height: 52px;
    padding: 0 14px;
    background: var(--color-field);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-field);

    &:focus-within {
      border-color: var(--color-focus);
      box-shadow: 0 0 0 2px
        color-mix(in srgb, var(--color-focus) 18%, transparent);
    }
  }

  &__amount-currency {
    flex: 0 0 auto;
    margin-right: 8px;
    font-size: 20px;
    font-weight: 750;
    color: var(--color-field-text);
  }

  &__amount-input {
    width: 100%;
    min-width: 0;
    padding: 10px 0;
    font: inherit;
    font-size: 18px;
    font-weight: 700;
    line-height: 1.4;
    color: var(--color-field-text);
    appearance: textfield;
    caret-color: var(--color-field-text);
    outline: 0;
    background: transparent;
    border: 0;

    &::-webkit-inner-spin-button,
    &::-webkit-outer-spin-button {
      margin: 0;
      appearance: none;
    }

    &::placeholder {
      color: var(--color-field-muted);
    }
  }

  &__sheet-actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
    margin-top: 22px;
  }

  &__verification {
    padding: 0 18px 18px;

    p {
      margin: 0 0 14px;
      font-size: 14px;
      line-height: 1.5;
      color: var(--color-text-2);
      text-align: center;
    }
  }

  &__pin-control {
    cursor: pointer;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }
}

@media (max-width: 359px) {
  .market-page {
    &__product-main {
      grid-template-columns: 92px minmax(0, 1fr);
      gap: 8px;
    }

    &__product-art {
      width: 92px;
      height: 92px;
    }

    &__price {
      font-size: 26px;
      white-space: nowrap;
    }

    &__stat {
      padding: 8px 6px;

      dt {
        font-size: 13px;
      }
    }
  }
}

:global(:root.van-theme-light) {
  .market-page {
    &__transfer-balance {
      border-color: var(--color-border);
    }

    &__plan {
      border-color: var(--color-border);
      box-shadow: 0 8px 24px rgb(13 15 53 / 8%);
    }

    &__utility,
    &__stats,
    &__term {
      border-color: var(--color-border);
    }
  }
}
</style>
