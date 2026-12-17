<script setup lang="ts">
import type {
  Product,
  ProductCustomerSummary,
  ProductOrderBalance,
  ProductPurchaseResult,
  WorkConfig,
} from '#/api/core';

import { computed, onMounted, ref, shallowRef, useId, watch } from 'vue';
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
import { useVipLevelFormat } from '#/components/vip-level/model';
import VipLevelEntry from '#/components/vip-level/vip-level-entry.vue';
import VipUpgradeDialog from '#/components/vip-level/vip-upgrade-dialog.vue';
import { useVipLevelProgress } from '#/composables/use-vip-level-progress';
import { weekdayMessageKeys } from '#/locales/message-keys';
import { useAuthStore } from '#/stores';
import { formatNairaString, parseNairaMinorUnits } from '#/utils/money';

type PendingOperation =
  | { amount: string; kind: 'transfer'; orderId: string }
  | { kind: 'purchase'; product: Product };

const EMPTY_SUMMARY: ProductCustomerSummary = {
  activeOrderCount: 0,
  earnedAmount: '0.00',
  earningBalance: '0.00',
  productId: '',
  withdrawableOrders: [],
  workCompletedToday: false,
  yesterdayEarnings: '0.00',
};
const workActionKeys = {
  completed: 'market.workCompleted',
  ready: 'market.startWork',
  unavailable: 'market.workUnavailable',
};

const { locale, t } = useI18n();
const formatVip = useVipLevelFormat();
const { loadProgress: loadVipProgress, state: vipProgress } =
  useVipLevelProgress();
const auth = useAuthStore();
const loading = ref(true);
const loadFailed = ref(false);
const paymentPassword = ref('');
const paymentTitleId = useId();
const pendingOperation = ref<PendingOperation>();
const products = ref<Product[]>([]);
const summaries = ref<ProductCustomerSummary[]>([]);
const showTransfer = ref(false);
const showPaymentKeyboard = ref(false);
const router = useRouter();
const selectedOrderId = ref('');
const selectedProduct = ref<Product>();
const submittingPassword = ref(false);
const transferAmount = ref('');
const vipUpgrade = shallowRef<ProductPurchaseResult>();
const workConfig = ref<WorkConfig>();
const workingProductId = ref<string>();

const summaryByProduct = computed(
  () => new Map(summaries.value.map((summary) => [summary.productId, summary])),
);
const marketBusy = computed(
  () => submittingPassword.value || Boolean(workingProductId.value),
);
const checkoutProduct = computed(() =>
  pendingOperation.value?.kind === 'purchase'
    ? pendingOperation.value.product
    : undefined,
);

const productCards = computed(() =>
  products.value.map((product) => {
    const summary = summaryFor(product);
    const remainingPurchases = Math.max(
      product.maxActiveOrders - summary.activeOrderCount,
      0,
    );
    return {
      canPurchase: product.status === 'ENABLED' && remainingPurchases > 0,
      price: formatMoney(product.amount),
      product,
      quota: formatQuota(product, summary.activeOrderCount, remainingPurchases),
      summary,
      workStatus: getWorkStatus(summary),
    };
  }),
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
    if (operation.kind === 'purchase') {
      const result = await purchaseProduct({
        paymentPassword: value,
        productId: operation.product.id,
      });
      if (result.vipLevel > result.previousVipLevel) {
        vipUpgrade.value = result;
      } else {
        showToast({
          message: t('market.purchaseSuccess', {
            experience: formatVip.experience(result.earnedExperience),
          }),
          wordBreak: 'break-word',
        });
      }
    } else {
      await transferProductEarnings(operation.orderId, operation.amount, value);
      showToast({ message: t('market.transferSuccess'), type: 'success' });
      showTransfer.value = false;
    }
    closePaymentPassword();
    const refreshes = [refreshSummaries(), auth.getUserInfo()];
    if (operation.kind === 'purchase') refreshes.push(loadVipProgress());
    await Promise.allSettled(refreshes);
  } catch {
    paymentPassword.value = '';
  } finally {
    submittingPassword.value = false;
  }
});

function formatMoney(value: string) {
  return formatNairaString(value, locale.value);
}

function summaryFor(product: Product) {
  return (
    (auth.authenticated && summaryByProduct.value.get(product.id)) ||
    EMPTY_SUMMARY
  );
}

function selectedSummary() {
  return selectedProduct.value
    ? summaryFor(selectedProduct.value)
    : EMPTY_SUMMARY;
}

function getWorkStatus(
  summary: ProductCustomerSummary,
): keyof typeof workActionKeys | undefined {
  if (summary.activeOrderCount === 0) return;
  if (summary.workCompletedToday) return 'completed';
  return workConfig.value?.workAllowed === false ? 'unavailable' : 'ready';
}

function formatCount(value: number) {
  return new Intl.NumberFormat(locale.value).format(value);
}

function formatQuota(
  product: Product,
  activeOrderCount: number,
  remainingPurchases: number,
) {
  if (activeOrderCount === 0) {
    return product.status === 'ENABLED'
      ? t(
          'market.purchaseLimit',
          { count: formatCount(product.maxActiveOrders) },
          product.maxActiveOrders,
        )
      : '';
  }
  const activeOrders = t(
    'market.activeOrders',
    { count: formatCount(activeOrderCount) },
    activeOrderCount,
  );
  if (product.status === 'DISABLED') return activeOrders;

  const capacity =
    remainingPurchases > 0
      ? t(
          'market.remainingPurchases',
          { count: formatCount(remainingPurchases) },
          remainingPurchases,
        )
      : t('market.purchaseLimitReached');
  return `${activeOrders} · ${capacity}`;
}

async function loadMarket() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const [nextProducts] = await Promise.all([
      getProductList(),
      loadSummaries(),
      auth.authenticated && auth.userInfo?.paymentPasswordSet === undefined
        ? auth.getUserInfo()
        : undefined,
    ]);
    products.value = nextProducts;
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

async function refreshSummaries() {
  try {
    await loadSummaries();
  } catch {
    loadFailed.value = true;
  }
}

async function requireAuthentication() {
  if (auth.authenticated) return true;
  await router.push({
    name: 'login',
    query: { redirect: encodeURIComponent('/market') },
  });
  return false;
}

async function startWork(product: Product) {
  if (marketBusy.value || getWorkStatus(summaryFor(product)) !== 'ready')
    return;
  workingProductId.value = product.id;
  try {
    const result = await completeWork(product.id).catch(() => undefined);
    if (!result) return;
    const { completedOrderCount, totalEarnings } = result;
    const earnings = t(
      'market.workSuccess',
      {
        count: formatCount(completedOrderCount),
        total: formatMoney(totalEarnings),
      },
      completedOrderCount,
    );
    showToast({
      message: `${t('market.workCompleted')}\n${earnings}`,
      wordBreak: 'break-word',
    });
    await refreshSummaries();
  } finally {
    workingProductId.value = undefined;
  }
}

async function openPurchase(product: Product) {
  if (marketBusy.value || !(await requireAuthentication())) return;
  if (auth.userInfo?.paymentPasswordSet === false) {
    showToast({ message: t('market.setPaymentPassword'), type: 'fail' });
    await router.push({ name: 'security-payment-password' });
    return;
  }
  openPaymentPassword({ kind: 'purchase', product });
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
    kind: 'transfer',
    orderId: order.orderId,
  });
}

function openPaymentPassword(operation: PendingOperation) {
  pendingOperation.value = operation;
  paymentPassword.value = '';
  showPaymentKeyboard.value = true;
}

function closePaymentPassword() {
  showPaymentKeyboard.value = false;
  paymentPassword.value = '';
  pendingOperation.value = undefined;
}

function cancelPaymentPassword() {
  if (!submittingPassword.value) closePaymentPassword();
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

    <VipLevelEntry class="market-page__vip" compact :state="vipProgress" />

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
    <section v-else-if="productCards.length === 0" class="market-page__state">
      <EmptyState :description="t('market.empty')" />
    </section>
    <section v-else class="market-page__plans" :aria-label="t('market.title')">
      <p
        v-if="auth.authenticated && workConfig"
        class="market-page__work-schedule"
      >
        {{ t('market.allowedWeekdays', { days: formatWeekdays() }) }}
      </p>
      <article
        v-for="(
          { canPurchase, price, product, quota, summary, workStatus },
          productIndex
        ) in productCards"
        :key="product.id"
        class="market-page__plan"
      >
        <header class="market-page__product-header">
          <h2 class="market-page__product-title">
            {{ product.name }}
          </h2>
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
                'market-page__price--compact': price.length > 10,
              }"
            >
              {{ price }}
            </strong>
            <p
              v-if="product.status === 'ENABLED'"
              class="market-page__experience"
            >
              <van-icon name="star-o" aria-hidden="true" />
              {{
                t('market.earnExperience', {
                  experience: formatVip.experience(product.amount),
                })
              }}
            </p>
          </div>
        </div>

        <p v-if="quota" class="market-page__quota">{{ quota }}</p>
        <div class="market-page__actions">
          <van-button
            v-if="workStatus"
            class="market-page__action"
            type="primary"
            :disabled="
              workStatus !== 'ready' ||
              (marketBusy && workingProductId !== product.id)
            "
            :loading="workingProductId === product.id"
            @click="startWork(product)"
          >
            <van-icon
              v-if="workStatus !== 'unavailable'"
              :name="workStatus === 'completed' ? 'success' : 'play-circle-o'"
              aria-hidden="true"
            />
            {{ t(workActionKeys[workStatus]) }}
          </van-button>
          <van-button
            v-if="canPurchase"
            class="market-page__action"
            type="primary"
            :disabled="marketBusy"
            :plain="workStatus === 'ready'"
            @click="openPurchase(product)"
          >
            {{ t('market.purchase') }}
          </van-button>
          <van-button
            v-else-if="!workStatus"
            class="market-page__action"
            disabled
          >
            {{ t('market.disabled') }}
          </van-button>
        </div>

        <dl class="market-page__stats">
          <div class="market-page__stat">
            <dt>{{ t('market.balance') }}</dt>
            <dd>{{ formatMoney(summary.earningBalance) }}</dd>
          </div>
          <div class="market-page__stat">
            <dt>{{ t('market.yesterdayEarnings') }}</dt>
            <dd>{{ formatMoney(summary.yesterdayEarnings) }}</dd>
          </div>
          <div class="market-page__stat">
            <dt>{{ t('market.totalEarnings') }}</dt>
            <dd>{{ formatMoney(summary.earnedAmount) }}</dd>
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
    class="market-page__verification-dialog"
    :class="{
      'market-page__verification-dialog--keyboard':
        showPaymentKeyboard && !submittingPassword,
    }"
    :aria-labelledby="paymentTitleId"
    :cancel-button-text="t('market.cancel')"
    :show="Boolean(pendingOperation)"
    :show-cancel-button="!checkoutProduct && !submittingPassword"
    :show-confirm-button="false"
    @keydown.esc="cancelPaymentPassword"
    @update:show="!$event && cancelPaymentPassword()"
  >
    <template #title>
      <span :id="paymentTitleId">{{
        t(checkoutProduct ? 'market.confirmPurchase' : 'market.paymentPassword')
      }}</span>
      <button
        v-if="checkoutProduct && !submittingPassword"
        class="market-page__cancel-payment"
        type="button"
        :aria-label="t('market.cancel')"
        @click="cancelPaymentPassword"
      >
        <van-icon name="cross" aria-hidden="true" />
      </button>
    </template>
    <div class="market-page__verification">
      <dl v-if="checkoutProduct" class="market-page__purchase-review">
        <div>
          <dt>{{ t('market.productName') }}</dt>
          <dd>{{ checkoutProduct.name }}</dd>
        </div>
        <div>
          <dt>{{ t('market.purchaseAmount') }}</dt>
          <dd>{{ formatMoney(checkoutProduct.amount) }}</dd>
        </div>
        <div>
          <dt>{{ t('market.experienceAvailable') }}</dt>
          <dd class="market-page__purchase-experience">
            +{{ formatVip.experience(checkoutProduct.amount) }}
          </dd>
        </div>
      </dl>
      <p>{{ t('market.paymentPasswordPrompt') }}</p>
      <div
        class="market-page__pin-control"
        role="button"
        :tabindex="submittingPassword ? -1 : 0"
        :aria-disabled="submittingPassword"
        :aria-label="`${t('market.paymentPassword')} ${paymentPassword.length}/6`"
        @click="showPaymentKeyboard = !submittingPassword"
        @keydown.enter.prevent="showPaymentKeyboard = !submittingPassword"
        @keydown.space.prevent="showPaymentKeyboard = !submittingPassword"
      >
        <van-password-input
          class="market-page__pin"
          :focused="showPaymentKeyboard && !submittingPassword"
          :gutter="6"
          :value="paymentPassword"
          @focus="showPaymentKeyboard = !submittingPassword"
        />
      </div>
      <van-loading
        v-if="submittingPassword"
        size="20"
        class="market-page__verification-loading"
      />
    </div>
  </van-dialog>

  <van-number-keyboard
    v-model="paymentPassword"
    :maxlength="6"
    :show="
      Boolean(pendingOperation) && showPaymentKeyboard && !submittingPassword
    "
    :title="t('market.paymentPassword')"
    :z-index="2100"
    @blur="showPaymentKeyboard = false"
  />

  <VipUpgradeDialog
    v-if="vipUpgrade"
    :result="vipUpgrade"
    @close="vipUpgrade = undefined"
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
    gap: 16px;
    padding: 12px var(--page-inset) 24px;
  }

  &__vip {
    margin: 14px var(--page-inset) 0;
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
    margin-top: 4px;
    font-size: clamp(24px, 7vw, 30px);
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.2;
    color: var(--color-text);
    letter-spacing: -0.025em;
    overflow-wrap: anywhere;
  }

  &__experience {
    display: flex;
    gap: 5px;
    align-items: baseline;
    margin: 7px 0 0;
    font-size: 12px;
    font-weight: 550;
    color: var(--color-warning);
    overflow-wrap: anywhere;

    .van-icon {
      flex: 0 0 auto;
    }
  }

  &__quota {
    margin: -4px 18px 12px;
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__actions {
    display: flex;
    gap: 10px;
    margin: 0 18px 18px;
  }

  &__action {
    flex: 1;
    min-width: 0;
    height: auto;
    min-height: 46px;
    padding: 7px;
    font-size: 14px;
    font-weight: 550;
    line-height: 1.3;
    overflow-wrap: anywhere;

    .van-icon {
      margin-inline-end: 3px;
      font-size: 15px;
    }

    &.van-button--disabled {
      color: var(--color-text-2);
      background: var(--color-field);
      border-color: var(--color-edge);
      opacity: 1;
    }
  }

  &__stats {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 8px;
    padding: 0 0 16px;
    margin: 0 18px;
  }

  &__stat {
    min-width: 0;

    dt {
      min-height: 32px;
      margin: 0 0 3px;
      font-size: 12px;
      line-height: 1.4;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-size: 16px;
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
    padding: 12px 18px 16px;

    p {
      margin: 0 0 10px;
      font-size: 13px;
      line-height: 1.5;
      color: var(--color-text-2);
      text-align: center;
    }
  }

  &__cancel-payment {
    position: absolute;
    top: 8px;
    right: 8px;
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    font-size: 18px;
    color: var(--color-text-2);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: var(--radius-round);
  }

  &__purchase-review {
    display: grid;
    gap: 7px;
    padding-bottom: 10px;
    margin: 0 0 10px;
    font-size: 14px;
    border-bottom: 1px solid var(--color-edge);

    div {
      display: grid;
      grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
      gap: 10px;
      align-items: baseline;
    }

    dt {
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-weight: 550;
      font-variant-numeric: tabular-nums;
      text-align: right;
      overflow-wrap: anywhere;
    }
  }

  &__purchase-experience {
    color: var(--color-warning);
  }

  &__pin-control {
    cursor: pointer;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  :deep(.van-password-input.market-page__pin) {
    margin: 0;
  }

  :deep(.market-page__pin .van-password-input__security li) {
    border-radius: var(--radius-button);
  }

  &__verification-loading {
    margin: 12px auto 0;
    text-align: center;
  }
}

:global(.van-dialog.market-page__verification-dialog) {
  --van-dialog-header-padding-top: 20px;
  --van-dialog-radius: var(--radius-popup);
}

:global(.van-dialog.market-page__verification-dialog--keyboard) {
  --market-keyboard-height: calc(284px + env(safe-area-inset-bottom));

  top: calc((100% - var(--market-keyboard-height)) / 2);
  max-height: calc(100dvh - var(--market-keyboard-height) - 16px);
  overflow-y: auto;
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

    &__quota,
    &__actions,
    &__stats {
      margin-inline: 14px;
    }
  }
}

.market-page__price--compact {
  font-size: clamp(18px, 5vw, 24px);
}
</style>
