<script setup lang="ts">
import type {
  ComputeWallet,
  ComputeWalletRecord,
  ComputeWalletRecordType,
} from '#/api/core';

import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { formatDateTime } from '@vben/utils';

import { gsap } from 'gsap';
import { ScrollTrigger } from 'gsap/ScrollTrigger';

import {
  getComputeWallet,
  getComputeWalletRecords,
  storeInComputeWallet,
  takeOutComputeWallet,
} from '#/api/core';
import computeCore from '#/assets/images/compute-core.png';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore, useThemeStore } from '#/stores';
import {
  compareMoneyStrings,
  formatNairaString,
  multiplyMoneyByPercentage,
  parseNairaMinorUnits,
} from '#/utils/money';

import EarningTierSheet from './components/earning-tier-sheet.vue';

gsap.registerPlugin(ScrollTrigger);
const pageElement = ref<HTMLElement>();
let motion: ReturnType<typeof gsap.matchMedia> | undefined;
const { t, locale } = useI18n();
const router = useRouter();
const auth = useAuthStore();
const theme = useThemeStore();
const wallet = ref<ComputeWallet>();
const estimatedTodayEarnings = computed(() =>
  wallet.value
    ? multiplyMoneyByPercentage(
        wallet.value.balance,
        wallet.value.dailyEarningRate,
      )
    : '0.00',
);
const loading = ref(true);
const refreshing = ref(false);
const failed = ref(false);
const records = ref<ComputeWalletRecord[]>([]);
const recordLoading = ref(false);
const recordFailed = ref(false);
const finished = ref(false);
const selectedType = ref<'ALL' | ComputeWalletRecordType>('ALL');
const types: ('ALL' | ComputeWalletRecordType)[] = [
  'ALL',
  'TRANSFER_IN',
  'TRANSFER_OUT',
  'EARNING',
];
let nextPage = 1;
let recordRequest = 0;
const sheetOpen = ref(false);
const tiersOpen = ref(false);
const operation = ref<'store' | 'takeOut'>('store');
const actionMessageKeys = {
  store: 'computeWallet.store',
  takeOut: 'computeWallet.takeOut',
} as const;
const typeMessageKeys = {
  ALL: 'computeWallet.types.ALL',
  TRANSFER_IN: 'computeWallet.types.TRANSFER_IN',
  TRANSFER_OUT: 'computeWallet.types.TRANSFER_OUT',
  EARNING: 'computeWallet.types.EARNING',
} as const;

const amount = ref('');
const paymentPassword = ref('');
const passwordOpen = ref(false);
const showPaymentKeyboard = ref(false);
const pendingTransfer = ref<{ amount: string; kind: 'store' | 'takeOut' }>();
const submitting = ref(false);
const transferFailed = ref(false);
const sourceBalance = computed(() =>
  operation.value === 'store'
    ? (auth.userInfo?.balance ?? '0.00')
    : (wallet.value?.balance ?? '0.00'),
);
const actionLabel = computed(() => t(actionMessageKeys[operation.value]));
const sourceLabel = computed(() =>
  t(operation.value === 'store' ? 'fund.balance' : 'computeWallet.balance'),
);
const destinationLabel = computed(() =>
  t(operation.value === 'store' ? 'computeWallet.balance' : 'fund.balance'),
);
const recordIcons = {
  EARNING: 'chart-trending-o',
  TRANSFER_IN: 'plus',
  TRANSFER_OUT: 'upgrade',
} as const;
async function refresh() {
  await Promise.all([loadSummary(), loadRecords(true)]);
}
async function pullRefresh() {
  try {
    await refresh();
  } finally {
    refreshing.value = false;
  }
}
async function animateOverview() {
  await nextTick();
  motion?.revert();
  if (!pageElement.value || !wallet.value || failed.value) return;
  motion = gsap.matchMedia();
  motion.add(
    '(prefers-reduced-motion: no-preference)',
    () => {
      gsap.fromTo(
        '.compute-wallet__core',
        { y: 12, rotate: -4, scale: 0.92 },
        {
          y: 0,
          rotate: 0,
          scale: 1,
          duration: 1.2,
          ease: 'expo.out',
        },
      );
      gsap.to('.compute-wallet__core-image', {
        y: -5,
        duration: 3.4,
        repeat: -1,
        yoyo: true,
        ease: 'sine.inOut',
      });
      gsap.fromTo(
        '.compute-wallet__history-title',
        { opacity: 0.78, y: 8 },
        {
          opacity: 1,
          y: 0,
          ease: 'none',
          scrollTrigger: {
            trigger: '.compute-wallet__history',
            start: 'top 95%',
            end: 'top 72%',
            scrub: true,
          },
        },
      );
    },
    pageElement.value,
  );
}

function refreshScrollLayout() {
  if (pageElement.value) ScrollTrigger.refresh();
}

function money(value: string) {
  return formatNairaString(value, locale.value);
}
function recordAmount(entry: ComputeWalletRecord) {
  return `${entry.type === 'TRANSFER_OUT' ? '−' : '+'}${money(entry.amount)}`;
}
function validAmount(value: string) {
  const units = parseNairaMinorUnits(value);
  return (
    units !== undefined &&
    units > 0n &&
    compareMoneyStrings(value, sourceBalance.value) <= 0
  );
}
async function loadSummary() {
  loading.value = true;
  failed.value = false;
  try {
    const [summary] = await Promise.all([
      getComputeWallet(),
      auth.getUserInfo(),
    ]);
    wallet.value = summary;
    await animateOverview();
  } catch {
    motion?.revert();
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
async function loadRecords(reset = false) {
  if (!reset && (recordLoading.value || finished.value)) return;
  const request = ++recordRequest;
  if (reset) {
    nextPage = 1;
    finished.value = false;
    records.value = [];
  }
  recordLoading.value = true;
  recordFailed.value = false;
  try {
    const result = await getComputeWalletRecords({
      currentPage: nextPage,
      pageSize: 10,
      type: selectedType.value === 'ALL' ? undefined : selectedType.value,
    });
    if (request !== recordRequest) return;
    records.value.push(...result.list);
    nextPage += 1;
    finished.value = result.currentPage >= result.totalPage;
  } catch {
    if (request === recordRequest) recordFailed.value = true;
  } finally {
    if (request === recordRequest) recordLoading.value = false;
  }
}
async function openTransfer(kind: 'store' | 'takeOut') {
  if (
    !wallet.value ||
    loading.value ||
    failed.value ||
    passwordOpen.value ||
    submitting.value
  )
    return;
  if (!auth.userInfo?.paymentPasswordSet) {
    showToast(t('computeWallet.setPassword'));
    await router.push({ name: 'security-payment-password' });
    return;
  }
  operation.value = kind;
  amount.value = '';
  paymentPassword.value = '';
  transferFailed.value = false;
  sheetOpen.value = true;
}
function useAll() {
  const [whole = '0', fraction = ''] = sourceBalance.value.split('.');
  amount.value = `${whole}.${fraction.padEnd(2, '0').slice(0, 2)}`;
}
function requestPaymentPassword() {
  if (submitting.value || passwordOpen.value) return;
  if (!validAmount(amount.value)) {
    showToast({ message: t('computeWallet.invalidAmount'), type: 'fail' });
    return;
  }
  pendingTransfer.value = { amount: amount.value, kind: operation.value };
  paymentPassword.value = '';
  transferFailed.value = false;
  passwordOpen.value = true;
  showPaymentKeyboard.value = true;
}
function closePaymentPassword() {
  passwordOpen.value = false;
  showPaymentKeyboard.value = false;
  paymentPassword.value = '';
  pendingTransfer.value = undefined;
}
async function submit() {
  const pending = pendingTransfer.value;
  if (!pending || submitting.value || !/^\d{6}$/u.test(paymentPassword.value))
    return;
  submitting.value = true;
  showPaymentKeyboard.value = false;
  transferFailed.value = false;
  try {
    const command = {
      amount: pending.amount,
      paymentPassword: paymentPassword.value,
    };
    await (pending.kind === 'store'
      ? storeInComputeWallet(command)
      : takeOutComputeWallet(command));
    sheetOpen.value = false;
    showToast({ type: 'success', message: t('computeWallet.success') });
    await refresh();
  } catch {
    transferFailed.value = true;
  } finally {
    closePaymentPassword();
    submitting.value = false;
  }
}
watch(paymentPassword, (value) => {
  if (passwordOpen.value && value.length === 6 && !submitting.value)
    void submit();
});
watch(sheetOpen, (open) => {
  if (!open && !submitting.value) closePaymentPassword();
});
watch(selectedType, () => void loadRecords(true));
watch(() => records.value.length, refreshScrollLayout, { flush: 'post' });
onMounted(() => void refresh());
onBeforeUnmount(() => motion?.revert());
</script>

<template>
  <main
    ref="pageElement"
    class="mobile-page compute-wallet"
    :class="{ 'compute-wallet--light': theme.resolvedTheme === 'light' }"
  >
    <NavBar
      left-arrow
      left-arrow-fallback="/fund"
      :title="t('computeWallet.title')"
      :border="false"
    >
      <template #title>
        <h1 class="compute-wallet__title">
          {{ t('computeWallet.title') }}
        </h1>
      </template>
    </NavBar>
    <van-pull-refresh
      v-model="refreshing"
      :disabled="sheetOpen || passwordOpen || submitting"
      @refresh="pullRefresh"
    >
      <div v-if="loading && !wallet" class="compute-wallet__state">
        <van-loading vertical>
          {{ t('computeWallet.loading') }}
        </van-loading>
      </div>
      <EmptyState
        v-else-if="failed"
        :description="t('computeWallet.loadFailed')"
      >
        <van-button type="primary" size="small" @click="refresh">
          {{ t('computeWallet.retry') }}
        </van-button>
      </EmptyState>
      <template v-else-if="wallet">
        <section
          class="compute-wallet__account"
          :aria-label="t('computeWallet.balance')"
        >
          <div class="compute-wallet__intro">
            <div class="compute-wallet__promise">
              <p class="compute-wallet__lead">
                <span>
                  {{ t('computeWallet.dailySettlement') }}
                </span>
                <span>
                  {{ t('computeWallet.flexibleAccess') }}
                </span>
              </p>
              <p class="compute-wallet__caption">
                {{ t('computeWallet.heroCaption') }}
              </p>
            </div>
            <div class="compute-wallet__core" aria-hidden="true">
              <img
                class="compute-wallet__core-image"
                :src="computeCore"
                alt=""
                width="600"
                height="600"
                decoding="async"
                fetchpriority="high"
              />
            </div>
          </div>
          <div class="compute-wallet__funds">
            <span class="compute-wallet__label">
              {{ t('computeWallet.balance') }}
            </span>
            <strong
              class="compute-wallet__balance"
              :class="{
                'compute-wallet__balance--compact':
                  money(wallet.balance).length > 15,
              }"
            >
              {{ money(wallet.balance) }}
            </strong>
          </div>
        </section>
        <div class="compute-wallet__actions">
          <van-button
            class="compute-wallet__store"
            type="primary"
            :aria-label="t('computeWallet.store')"
            :disabled="loading"
            @click="openTransfer('store')"
          >
            <span class="compute-wallet__action-content">
              <van-icon name="plus" aria-hidden="true" />
              {{ t('computeWallet.store') }}
            </span>
          </van-button>
          <van-button
            class="compute-wallet__take-out"
            :disabled="
              loading || compareMoneyStrings(wallet.balance, '0') === 0
            "
            :aria-label="t('computeWallet.takeOut')"
            @click="openTransfer('takeOut')"
          >
            <span class="compute-wallet__action-content">
              <van-icon name="upgrade" aria-hidden="true" />
              {{ t('computeWallet.takeOut') }}
            </span>
          </van-button>
        </div>
        <dl class="compute-wallet__metrics">
          <div class="compute-wallet__metric">
            <dt>
              {{ t('computeWallet.rate') }}
            </dt>
            <dd>
              <button
                type="button"
                class="compute-wallet__rate-button"
                :aria-label="t('computeWallet.viewTiers')"
                @click="tiersOpen = true"
              >
                {{ wallet.dailyEarningRate }}<span>%</span>
                <van-icon name="arrow" aria-hidden="true" />
              </button>
            </dd>
          </div>
          <div class="compute-wallet__metric compute-wallet__metric--estimate">
            <dt>{{ t('computeWallet.estimatedTodayEarnings') }}</dt>
            <dd
              class="compute-wallet__estimate-value"
              :class="{
                'compute-wallet__estimate-value--compact':
                  money(estimatedTodayEarnings).length > 12,
              }"
            >
              {{ money(estimatedTodayEarnings) }}
            </dd>
          </div>
          <div class="compute-wallet__metric compute-wallet__metric--total">
            <dt>
              <van-icon name="chart-trending-o" aria-hidden="true" />
              {{ t('computeWallet.earningTotal') }}
            </dt>
            <dd>{{ money(wallet.earningTotal) }}</dd>
          </div>
        </dl>
        <details class="compute-wallet__rules" @toggle="refreshScrollLayout">
          <summary>
            <van-icon name="clock-o" aria-hidden="true" />
            <span>
              {{ t('computeWallet.settlementRules') }}
            </span>
            <span class="compute-wallet__zone">
              {{ wallet.timeZone }}
            </span>
            <van-icon name="arrow-down" aria-hidden="true" />
          </summary>
          <p>
            {{ t('computeWallet.rule', { zone: wallet.timeZone }) }}
          </p>
        </details>
      </template>
      <section
        class="compute-wallet__history"
        :aria-label="t('computeWallet.records')"
      >
        <h2 class="compute-wallet__history-title">
          {{ t('computeWallet.records') }}
        </h2>
        <van-tabs
          v-model:active="selectedType"
          class="compute-wallet__tabs"
          shrink
        >
          <van-tab
            v-for="type in types"
            :key="type"
            :name="type"
            :title="t(typeMessageKeys[type])"
          />
        </van-tabs>
        <div
          v-if="records.length === 0 && !recordLoading && !recordFailed"
          class="compute-wallet__empty"
        >
          <EmptyState :description="t('computeWallet.empty')">
            <template #image>
              <van-icon name="records-o" aria-hidden="true" />
            </template>
          </EmptyState>
          <p>
            {{ t('computeWallet.emptyHint') }}
          </p>
        </div>
        <details
          v-for="entry in records"
          :key="entry.id"
          class="compute-wallet__record"
          @toggle="refreshScrollLayout"
        >
          <summary>
            <span
              class="compute-wallet__record-icon"
              :class="{
                'compute-wallet__record-icon--earning':
                  entry.type === 'EARNING',
              }"
            >
              <van-icon :name="recordIcons[entry.type]" aria-hidden="true" />
            </span>
            <span class="compute-wallet__record-info">
              <strong>
                {{ t(typeMessageKeys[entry.type]) }}
              </strong>
              <time :datetime="entry.createTime">
                {{ formatDateTime(entry.createTime) }}
              </time>
            </span>
            <span class="compute-wallet__record-value">
              <strong
                :class="{
                  'compute-wallet__income': entry.type !== 'TRANSFER_OUT',
                }"
              >
                {{ recordAmount(entry) }}
              </strong>
              <van-icon name="arrow-down" aria-hidden="true" />
            </span>
          </summary>
          <dl>
            <div v-if="entry.settlementDate">
              <dt>
                {{ t('computeWallet.settlementDate') }}
              </dt>
              <dd>
                {{ entry.settlementDate }}
              </dd>
            </div>
            <div v-if="entry.settlementBalance !== null">
              <dt>
                {{ t('computeWallet.settlementBalance') }}
              </dt>
              <dd>
                {{ money(entry.settlementBalance) }} × {{ entry.earningRate }}%
              </dd>
            </div>
            <div>
              <dt>
                {{ t('computeWallet.balanceAfter') }}
              </dt>
              <dd>
                {{ money(entry.balanceAfter) }}
              </dd>
            </div>
          </dl>
        </details>
        <div class="compute-wallet__more">
          <van-loading v-if="recordLoading" />
          <van-button
            v-else-if="recordFailed"
            size="small"
            @click="loadRecords()"
          >
            {{ t('computeWallet.retry') }}
          </van-button>
          <van-button
            v-else-if="!finished"
            plain
            size="small"
            @click="loadRecords()"
          >
            {{ t('computeWallet.more') }}
          </van-button>
        </div>
      </section>
    </van-pull-refresh>
    <van-popup
      v-model:show="sheetOpen"
      position="bottom"
      round
      safe-area-inset-bottom
      :close-on-click-overlay="!submitting && !passwordOpen"
      :closeable="!submitting && !passwordOpen"
      class="compute-wallet__sheet"
      :aria-label="actionLabel"
    >
      <section class="compute-wallet__sheet-content">
        <h2>
          {{ actionLabel }}
        </h2>
        <div class="compute-wallet__transfer-route">
          <span>
            {{ sourceLabel }}
          </span>
          <van-icon name="arrow" aria-hidden="true" />
          <span>
            {{ destinationLabel }}
          </span>
        </div>
        <div class="compute-wallet__available">
          <span>
            {{ t('computeWallet.available') }}
          </span>
          <strong>
            {{ money(sourceBalance) }}
          </strong>
        </div>
        <form @submit.prevent="requestPaymentPassword">
          <label
            class="compute-wallet__amount-label"
            for="compute-wallet-amount"
          >
            {{ t('computeWallet.amount') }}
          </label>
          <div class="compute-wallet__amount-field">
            <span class="compute-wallet__amount-currency" aria-hidden="true">
              ₦
            </span>
            <input
              id="compute-wallet-amount"
              v-model="amount"
              name="amount"
              type="text"
              inputmode="decimal"
              autocomplete="off"
              :disabled="submitting || passwordOpen"
            />
            <button
              class="compute-wallet__all"
              type="button"
              :disabled="submitting || passwordOpen"
              @click="useAll"
            >
              {{ t('computeWallet.all') }}
            </button>
          </div>
          <p v-if="transferFailed" role="alert" class="compute-wallet__error">
            {{ t('computeWallet.transferFailed') }}
          </p>
          <div class="compute-wallet__sheet-actions">
            <van-button
              block
              native-type="button"
              :disabled="submitting || passwordOpen"
              @click="sheetOpen = false"
            >
              {{ t('computeWallet.cancel') }}
            </van-button>
            <van-button
              block
              type="primary"
              native-type="submit"
              :disabled="submitting || passwordOpen"
            >
              {{ actionLabel }}
            </van-button>
          </div>
        </form>
      </section>
    </van-popup>
    <EarningTierSheet v-if="wallet" v-model:show="tiersOpen" :wallet="wallet" />
    <van-dialog
      v-model:show="passwordOpen"
      class="compute-wallet__verification-dialog"
      :title="t('computeWallet.password')"
      :show-cancel-button="!submitting"
      :cancel-button-text="t('computeWallet.cancel')"
      :show-confirm-button="false"
      @cancel="closePaymentPassword"
    >
      <div class="compute-wallet__verification">
        <p>
          {{ t('computeWallet.passwordPrompt') }}
        </p>
        <strong v-if="pendingTransfer" class="compute-wallet__verify-amount">
          {{ actionLabel }} · {{ money(pendingTransfer.amount) }}
        </strong>
        <div
          class="compute-wallet__pin-control"
          role="button"
          :tabindex="submitting ? -1 : 0"
          :aria-label="`${t('computeWallet.password')} ${paymentPassword.length}/6`"
          :aria-disabled="submitting"
          @click="showPaymentKeyboard = !submitting"
          @keydown.enter.prevent="showPaymentKeyboard = !submitting"
          @keydown.space.prevent="showPaymentKeyboard = !submitting"
        >
          <van-password-input
            class="compute-wallet__pin"
            :gutter="6"
            :value="paymentPassword"
            :focused="showPaymentKeyboard && !submitting"
            @focus="showPaymentKeyboard = !submitting"
          />
        </div>
        <van-loading
          v-if="submitting"
          class="compute-wallet__verification-loading"
          size="20"
        />
      </div>
    </van-dialog>
    <van-number-keyboard
      v-model="paymentPassword"
      class="compute-wallet__keyboard"
      :maxlength="6"
      :show="passwordOpen && showPaymentKeyboard && !submitting"
      :title="t('computeWallet.password')"
      :z-index="2100"
      @blur="showPaymentKeyboard = false"
    />
  </main>
</template>

<style scoped lang="scss">
.compute-wallet {
  --wallet-accent: color-mix(in srgb, var(--color-primary) 70%, #61e7f2);
  --wallet-line: color-mix(in srgb, var(--color-primary) 22%, transparent);

  min-height: 100dvh;
  padding: 0 0 24px;
  overflow-x: clip;
  background: var(--color-canvas);

  &__rate-button {
    display: inline-flex;
    gap: 5px;
    align-items: center;
    min-height: 44px;
    padding: 0;
    font: inherit;
    color: inherit;
    white-space: nowrap;
    cursor: pointer;
    background: transparent;
    border: 0;

    .van-icon {
      margin-left: 5px;
      font-size: 13px;
      color: var(--wallet-accent);
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 4px;
      border-radius: 4px;
    }
  }

  &__title {
    margin: 0;
    font-size: 17px;
    font-weight: 600;
    line-height: 1.3;
    letter-spacing: -0.02em;
  }

  :deep(.van-pull-refresh) {
    overflow: clip visible;
  }

  &__account {
    position: relative;
    padding: 20px;
    margin: 14px var(--page-inset) 0;
    overflow: hidden;
    background:
      radial-gradient(
        ellipse at 92% 8%,
        color-mix(in srgb, var(--wallet-accent) 15%, transparent),
        transparent 60%
      ),
      linear-gradient(
        145deg,
        color-mix(in srgb, var(--color-recessed) 75%, var(--color-canvas)),
        var(--color-canvas)
      );
    border: 1px solid var(--wallet-line);
    border-radius: var(--radius-card);
    isolation: isolate;

    &::before {
      position: absolute;
      inset: 0 32px auto;
      height: 1px;
      content: '';
      background: linear-gradient(
        90deg,
        transparent,
        var(--wallet-accent),
        transparent
      );
      opacity: 0.6;
    }
  }

  &__intro {
    position: relative;
    min-height: 158px;
  }

  &__promise {
    position: relative;
    z-index: 1;
    width: 46%;
    padding-top: 14px;
  }

  &__lead {
    margin: 0;
    font-size: clamp(18px, 5vw, 21px);
    font-weight: 600;
    line-height: 1.45;
    letter-spacing: -0.02em;

    span {
      display: block;
    }
  }

  &__caption {
    margin: 10px 0 0;
    font-size: 12px;
    line-height: 1.6;
    color: var(--color-text-2);
  }

  &__core {
    position: absolute;
    top: -22px;
    right: -28px;
    width: clamp(174px, 53vw, 220px);
    pointer-events: none;
  }

  &__core-image {
    display: block;
    width: 100%;
    height: auto;
  }

  &__funds {
    position: relative;
    z-index: 2;
    padding-top: 4px;
  }

  &__label {
    display: block;
    font-size: 13px;
    color: var(--color-text-2);
  }

  &__balance {
    display: block;
    margin-top: 6px;
    font-size: clamp(36px, 11.5vw, 48px);
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.25;
    letter-spacing: -0.025em;
    overflow-wrap: anywhere;
  }

  &__balance--compact {
    font-size: clamp(28px, 8vw, 36px);
  }

  &__actions {
    position: sticky;
    top: calc(var(--van-nav-bar-height) + env(safe-area-inset-top));
    z-index: 4;
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
    padding: 14px var(--page-inset);
    background: var(--color-canvas);
  }

  &__actions :deep(.van-button) {
    min-height: 50px;
    font-size: 15px;
    font-weight: 600;
    border-radius: 12px;
    transition:
      background 180ms ease-out,
      transform 180ms ease-out;

    &:active {
      transform: translateY(1px);
    }
  }

  &__store {
    --van-button-primary-background: var(--wallet-accent);
    --van-button-primary-border-color: var(--wallet-accent);

    color: var(--color-on-primary);
  }

  &__take-out {
    background: var(--color-recessed);
    border-color: var(--wallet-line);
  }

  &__action-content {
    display: inline-flex;
    gap: 9px;
    align-items: center;
    justify-content: center;

    .van-icon {
      font-size: 20px;
    }
  }

  &__metrics {
    display: grid;
    grid-template-rows: auto auto auto;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 4px 16px;
    padding: 2px 2px 16px;
    margin: 8px var(--page-inset) 0;
    border-bottom: 1px solid var(--wallet-line);

    dt {
      display: flex;
      gap: 6px;
      align-items: flex-start;
      font-size: 12px;
      line-height: 1.5;
      color: var(--color-text-2);

      .van-icon {
        padding-top: 2px;
        font-size: 15px;
        color: var(--wallet-accent);
      }
    }

    dd {
      display: flex;
      align-items: center;
      align-self: baseline;
      min-height: 44px;
      margin: 0;
      font-size: 25px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      line-height: 1.3;
      overflow-wrap: anywhere;

      span {
        margin-left: 3px;
        font-size: 15px;
        color: var(--color-text-2);
      }

      &.compute-wallet__estimate-value--compact {
        font-size: clamp(14px, 4.2vw, 18px);
      }
    }
  }

  &__estimate-value {
    white-space: nowrap;
  }

  &__metric {
    display: grid;
    grid-template-rows: subgrid;
    grid-row: span 2;
    min-width: 0;

    &--estimate {
      padding-left: 16px;
      border-left: 1px solid var(--wallet-line);
    }

    &--total {
      display: flex;
      grid-row: auto;
      grid-column: 1 / -1;
      gap: 16px;
      align-items: center;
      justify-content: space-between;
      padding-top: 12px;
      margin-top: 8px;
      border-top: 1px solid var(--wallet-line);

      dd {
        justify-content: flex-end;
        min-width: 0;
        min-height: 28px;
        font-size: 18px;
        text-align: right;
      }
    }
  }

  &__rules {
    padding: 13px 0;
    margin: 0 var(--page-inset);
    border-bottom: 1px solid var(--wallet-line);

    summary {
      display: flex;
      gap: 8px;
      align-items: center;
      min-height: 24px;
      font-size: 12px;
      line-height: 1.5;
      color: var(--color-text-2);
      cursor: pointer;
      list-style: none;

      &::-webkit-details-marker {
        display: none;
      }

      &:focus-visible {
        outline: 2px solid var(--color-focus);
        outline-offset: 4px;
      }

      > .van-icon:first-child {
        font-size: 16px;
        color: var(--wallet-accent);
      }

      > .van-icon:last-child {
        flex-shrink: 0;
        transition: transform 180ms ease-out;
      }
    }

    &[open] summary > .van-icon:last-child {
      transform: rotate(180deg);
    }

    p {
      margin: 12px 0 0 24px;
      font-size: 12px;
      line-height: 1.7;
      color: var(--color-text-2);
    }
  }

  &__zone {
    margin-left: auto;
    text-align: right;
  }

  &__history {
    padding: 26px var(--page-inset) 0;
  }

  &__history-title {
    margin: 0 0 16px;
    font-size: 20px;
    font-weight: 600;
    letter-spacing: -0.02em;
  }

  &__tabs {
    --van-tabs-nav-background: transparent;
    --van-tab-text-color: var(--color-text-2);
    --van-tab-active-text-color: var(--color-text);
    --van-tabs-line-height: 50px;

    margin-bottom: 6px;

    :deep(.van-tabs__nav) {
      box-sizing: border-box;
      gap: 3px;
      padding: 3px;
      background: var(--color-recessed);
      border-radius: 11px;
    }

    :deep(.van-tab) {
      flex: 1;
      padding: 0 6px;
      font-size: 12px;
      border-radius: 8px;
      transition: background 160ms ease-out;
    }

    :deep(.van-tab--active) {
      font-weight: 600;
      background: var(--color-surface-solid);
    }

    :deep(.van-tabs__line) {
      display: none;
    }
  }

  &__record {
    border-bottom: 1px solid var(--wallet-line);

    summary {
      display: flex;
      gap: 12px;
      align-items: center;
      min-height: 86px;
      cursor: pointer;
      list-style: none;

      &::-webkit-details-marker {
        display: none;
      }

      &:focus-visible {
        outline: 2px solid var(--color-focus);
        outline-offset: 3px;
      }
    }

    dl {
      display: grid;
      gap: 10px;
      margin: -3px 0 18px 48px;
      font-size: 12px;
      line-height: 1.5;
      color: var(--color-text-2);

      div {
        display: flex;
        gap: 14px;
        justify-content: space-between;
      }

      dd {
        margin: 0;
        font-variant-numeric: tabular-nums;
        text-align: right;
        overflow-wrap: anywhere;
      }
    }

    &[open] .compute-wallet__record-value > .van-icon {
      transform: rotate(180deg);
    }
  }

  &__record-icon {
    display: grid;
    flex: 0 0 36px;
    place-items: center;
    width: 36px;
    height: 36px;
    font-size: 18px;
    color: var(--color-text-2);
    border: 1px solid var(--wallet-line);
    border-radius: 12px;
  }

  &__record-icon--earning {
    color: var(--wallet-accent);
    background: color-mix(in srgb, var(--wallet-accent) 8%, transparent);
    border-color: color-mix(in srgb, var(--wallet-accent) 35%, transparent);
  }

  &__record-info {
    min-width: 0;

    strong {
      display: block;
      font-size: 14px;
      font-weight: 500;
    }

    time {
      display: block;
      margin-top: 6px;
      font-size: 11px;
      color: var(--color-text-2);
    }
  }

  &__record-value {
    display: flex;
    flex: 1;
    gap: 8px;
    align-items: center;
    justify-content: flex-end;
    min-width: 0;

    strong {
      font-size: 15px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      text-align: right;
      overflow-wrap: anywhere;
    }

    > .van-icon {
      font-size: 10px;
      color: var(--color-text-3);
      transition: transform 180ms ease-out;
    }
  }

  &__income {
    color: var(--color-success);
  }

  &__more,
  &__state {
    display: flex;
    justify-content: center;
    padding: 28px 0;
  }

  &__empty {
    text-align: center;

    :deep(.van-empty) {
      padding: 28px 0 0;
    }

    :deep(.van-empty__image) {
      display: grid;
      place-items: center;
      width: 46px;
      height: 46px;
      font-size: 30px;
      color: var(--color-text-2);
    }

    :deep(.van-empty__description) {
      padding: 0;
      margin-top: 14px;
      font-size: 14px;
      color: var(--color-text);
    }

    > p {
      max-width: 28ch;
      margin: 8px auto 0;
      font-size: 12px;
      line-height: 1.65;
      color: var(--color-text-2);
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

    h2 {
      padding-right: 32px;
      margin: 0;
      font-size: 22px;
      font-weight: 700;
      line-height: 1.3;
    }
  }

  &__transfer-route {
    display: flex;
    gap: 10px;
    align-items: center;
    margin-top: 10px;
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);

    > .van-icon {
      color: var(--color-text);
    }
  }

  &__available {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 14px;
    align-items: center;
    justify-content: space-between;
    padding: 13px;
    margin: 18px 0 0;
    background: var(--color-nav);
    border-radius: var(--radius-field);

    span {
      font-size: 14px;
      color: var(--color-text-2);
    }

    strong {
      font-size: 22px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      color: var(--color-warning);
    }
  }

  &__amount-label {
    display: block;
    margin: 18px 0 8px;
    font-size: 14px;
    font-weight: 700;
  }

  &__amount-field {
    display: flex;
    gap: 8px;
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

    input {
      width: 100%;
      min-width: 0;
      padding: 10px 0;
      font: inherit;
      font-size: 18px;
      font-weight: 700;
      line-height: 1.4;
      color: var(--color-field-text);
      caret-color: var(--color-field-text);
      outline: 0;
      background: transparent;
      border: 0;
    }
  }

  &__amount-currency {
    flex: 0 0 auto;
    font-size: 20px;
    font-weight: 550;
    color: var(--color-field-text);
  }

  &__all {
    min-width: 44px;
    min-height: 44px;
    padding: 0 4px;
    color: var(--color-primary);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 6px;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
    }
  }

  &__sheet-actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
    margin-top: 22px;
  }

  &__verification {
    padding: 14px 16px 20px;

    p {
      margin: 0 0 16px;
      font-size: 13px;
      line-height: 20px;
      color: var(--color-text-2);
      text-align: center;
    }
  }

  &__verify-amount {
    display: block;
    margin: 0 0 18px;
    font-size: 20px;
    font-weight: 550;
    font-variant-numeric: tabular-nums;
    text-align: center;
  }

  &__pin-control {
    cursor: pointer;
    border-radius: var(--radius-card);

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  :deep(.van-password-input.compute-wallet__pin) {
    margin: 0;
  }

  :deep(.compute-wallet__pin .van-password-input__security) {
    overflow: visible;
  }

  :deep(.compute-wallet__pin .van-password-input__security li) {
    border: 1px solid var(--color-border);
    border-radius: 6px;
  }

  &__verification-loading {
    margin: 14px auto 0;
    text-align: center;
  }

  &__error {
    margin: 14px 0 0;
    font-size: 12px;
    line-height: 1.6;
    color: var(--color-danger);
  }
}

:global(.compute-wallet__verification-dialog) {
  --van-dialog-radius: 8px;
  --van-dialog-width: min(360px, calc(100vw - 32px));

  top: auto;
  bottom: calc(348px + env(safe-area-inset-bottom));
  transform: none;
}

:global(.van-number-keyboard.compute-wallet__keyboard) {
  right: 0;
  width: min(100%, var(--mobile-page-width));
  margin: 0 auto;
}

.compute-wallet--light {
  --wallet-accent: #287f8a;
  --wallet-line: color-mix(in srgb, #287f8a 22%, transparent);
}

@media (max-width: 359px) {
  .compute-wallet__promise {
    width: 50%;
  }

  .compute-wallet__lead {
    font-size: 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .compute-wallet :deep(*) {
    transition: none !important;
    animation: none !important;
  }

  .compute-wallet__actions {
    position: sticky;
    top: calc(var(--van-nav-bar-height) + env(safe-area-inset-top));
  }
}
</style>
