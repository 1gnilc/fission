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

import {
  completeWork,
  getProductList,
  getProductSummaryList,
  getWorkConfig,
  purchaseProduct,
  transferProductEarnings,
} from '#/api/core';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { weekdayMessageKeys } from '#/locales/message-keys';
import { useAuthStore } from '#/stores';
import { formatNairaString, parseNairaMinorUnits } from '#/utils/money';

type ProductActionStatus =
  | 'available'
  | 'closed'
  | 'completed'
  | 'disabled'
  | 'ready';
type PendingOperation =
  | { amount: string; orderId: string; type: 'transfer' }
  | { productId: string; type: 'purchase' };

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

function confirmTransfer() {
  const order = selectedOrder.value;
  const amount = parseNairaMinorUnits(transferAmount.value);
  const earningBalance = order
    ? parseNairaMinorUnits(order.earningBalance)
    : undefined;
  if (
    !order ||
    amount === undefined ||
    amount < 1n ||
    earningBalance === undefined ||
    amount > earningBalance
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
    <NavBar locale :title="t('market.title')" />
    <header class="mobile-page__title-group market-page__heading">
      <h1 class="mobile-page__heading">{{ t('market.title') }}</h1>
      <button
        class="market-page__orders-button"
        type="button"
        :aria-label="t('market.productOrders.title')"
        :title="t('market.productOrders.title')"
        @click="openProductOrders"
      >
        <van-icon name="orders-o" aria-hidden="true" />
      </button>
    </header>

    <section v-if="loading" class="market-page__state">
      <van-loading vertical>{{ t('market.loading') }}</van-loading>
    </section>
    <section v-else-if="loadFailed" class="market-page__state">
      <EmptyState :description="t('market.loadFailed')">
        <van-button size="small" type="primary" @click="loadMarket">
          {{ t('market.retry') }}
        </van-button>
      </EmptyState>
    </section>
    <section v-else-if="products.length === 0" class="market-page__state">
      <EmptyState :description="t('market.empty')" />
    </section>
    <section v-else class="market-page__plans" :aria-label="t('market.title')">
      <p v-if="workConfig" class="market-page__work-schedule">
        {{ t('market.allowedWeekdays', { days: formatWeekdays() }) }}
      </p>
      <article
        v-for="(product, productIndex) in products"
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
            <van-icon name="clock-o" aria-hidden="true" />
            {{ product.periodDays }} {{ t('market.days') }}
          </span>
        </header>

        <div class="market-page__product-main">
          <figure class="market-page__product-art">
            <img
              :src="product.imageUrl"
              :alt="product.name"
              :loading="productIndex === 0 ? 'eager' : 'lazy'"
              decoding="async"
              width="480"
              height="600"
            />
          </figure>

          <div class="market-page__access">
            <p class="market-page__access-label">
              {{ t('market.productAmount') }}
            </p>
            <strong
              class="market-page__price"
              :class="{
                'market-page__price--compact':
                  formatMoney(product.amount).length > 10,
              }"
            >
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
  background: var(--color-page-gradient);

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
    gap: 20px;
    padding: 16px var(--page-inset) 24px;
  }

  &__work-schedule {
    padding: 0 0 4px;
    margin: 0;
    font-size: 12px;
    line-height: 1.6;
    color: var(--color-text-2);
  }

  &__plan {
    overflow: hidden;
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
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
    padding: 18px 18px 0;
  }

  &__product-identity {
    display: flex;
    gap: 10px;
    align-items: center;
    min-width: 0;
  }

  &__product-index {
    flex: 0 0 auto;
    padding-right: 10px;
    font-size: 12px;
    color: var(--color-text-2);
    border-right: 1px solid var(--color-edge);
  }

  &__product-title {
    min-width: 0;
    margin: 0;
    font-size: 18px;
    font-weight: 550;
    line-height: 1.3;
    overflow-wrap: anywhere;
  }

  &__term {
    display: flex;
    flex: 0 0 auto;
    gap: 6px;
    align-items: center;
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__product-main {
    display: grid;
    grid-template-columns: 104px minmax(0, 1fr);
    gap: 16px;
    align-items: center;
    padding: 18px;
  }

  &__product-art {
    display: grid;
    place-items: center;
    width: 104px;
    height: 130px;
    margin: 0;
    overflow: hidden;
    background: color-mix(in srgb, var(--color-canvas) 22%, transparent);
    border-radius: var(--radius-icon);

    img {
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  &__access {
    min-width: 0;
  }

  &__access-label {
    margin: 0;
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);
  }

  &__price {
    display: block;
    margin: 6px 0 14px;
    font-size: clamp(24px, 7vw, 30px);
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.2;
    color: var(--color-text);
    letter-spacing: -0.025em;
    overflow-wrap: anywhere;
  }

  &__action {
    display: flex;
    gap: 7px;
    align-items: center;
    justify-content: center;
    width: 100%;
    min-height: 46px;
    padding: 6px 10px;
    font-size: 16px;
    font-weight: 550;
    line-height: 1.2;
    color: var(--color-on-primary);
    cursor: pointer;
    background: var(--color-primary);
    border: 1px solid color-mix(in srgb, var(--color-text) 14%, transparent);
    border-radius: var(--radius-button);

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
    gap: 12px;
    padding: 0 0 16px;
    margin: 0 18px;
  }

  &__stat {
    min-width: 0;

    dt {
      min-height: 34px;
      margin: 0 0 6px;
      font-size: 12px;
      line-height: 1.4;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-size: 17px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      line-height: 1.3;
      overflow-wrap: anywhere;
    }
  }

  &__utilities {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    padding: 5px 10px;
    border-top: 1px solid var(--color-edge);
  }

  &__utility {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: center;
    min-width: 0;
    min-height: 44px;
    padding: 8px;
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);
    cursor: pointer;
    background: transparent;
    border: 0;

    .van-icon {
      flex: 0 0 auto;
      font-size: 18px;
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
    font-weight: 550;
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

.market-page__heading {
  position: relative;
  padding-right: 60px;
}

.market-page__heading .market-page__orders-button {
  position: absolute;
  top: 8px;
  right: var(--page-inset);
  margin: 0;
  color: var(--color-text);
  background: var(--color-surface);
  border-radius: 50%;
}

@media (max-width: 359px) {
  .market-page {
    &__stat dd {
      font-size: 14px;
    }

    &__product-main {
      grid-template-columns: 96px minmax(0, 1fr);
      gap: 12px;
      padding-inline: 14px;
    }

    &__product-art {
      width: 96px;
      height: 120px;
    }

    &__product-header {
      padding-inline: 14px;
    }

    &__product-title {
      font-size: 16px;
    }

    &__stats {
      gap: 8px;
      padding-inline: 14px;
    }
  }
}

.market-page__price--compact {
  font-size: clamp(18px, 5vw, 24px);
}
</style>
