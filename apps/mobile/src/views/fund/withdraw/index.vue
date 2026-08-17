<script setup lang="ts">
import type { FinanceApi } from '#/api/core';

import { computed, onMounted, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import axios from 'axios';

import {
  getWithdrawalAccounts,
  getWithdrawalConfig,
  submitWithdrawal,
} from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import {
  compareMoneyStrings,
  formatNairaString,
  multiplyMoneyByPercentage,
  subtractMoneyStrings,
} from '#/utils/money';

const { locale, t } = useI18n();
const router = useRouter();
const auth = useAuthStore();
const accountSheetOpen = ref(false);
const accounts = ref<FinanceApi.WithdrawalAccount[]>([]);
const config = ref<FinanceApi.WithdrawalConfig>();
const dataError = ref(false);
const dataLoading = ref(false);
const paymentPassword = ref('');
const refreshing = ref(false);
const selectedAccountId = ref<string>();
const selectedAmount = ref('0.00');
const showPaymentKeyboard = ref(false);
const showPaymentPasswordDialog = ref(false);
const submitting = ref(false);
const selectedAccount = computed(() =>
  accounts.value.find(({ id }) => id === selectedAccountId.value),
);
const availableBalance = computed(() => auth.userInfo?.balance ?? '0.00');
const feeAmount = computed(() =>
  config.value
    ? multiplyMoneyByPercentage(selectedAmount.value, config.value.feeRate)
    : '0.00',
);
const netAmount = computed(() =>
  compareMoneyStrings(selectedAmount.value, feeAmount.value) > 0
    ? subtractMoneyStrings(selectedAmount.value, feeAmount.value)
    : '0.00',
);
const canSubmit = computed(
  () =>
    Boolean(config.value) &&
    Boolean(selectedAccount.value) &&
    !submitting.value &&
    !isAmountUnavailable(selectedAmount.value),
);
const percentFormatter = computed(
  () =>
    new Intl.NumberFormat(locale.value, {
      maximumFractionDigits: 2,
      style: 'percent',
    }),
);

function formatMoney(amount: string) {
  return formatNairaString(amount, locale.value);
}

function selectAccount(accountId: string) {
  selectedAccountId.value = accountId;
  accountSheetOpen.value = false;
}

async function requestPaymentPassword() {
  if (!canSubmit.value) return;
  if (auth.userInfo?.paymentPasswordSet === false) {
    showToast({ message: t('withdraw.setPaymentPassword'), type: 'fail' });
    await router.push({ name: 'my-security-payment-password' });
    return;
  }

  paymentPassword.value = '';
  showPaymentPasswordDialog.value = true;
  showPaymentKeyboard.value = true;
}

function cancelPaymentPassword() {
  paymentPassword.value = '';
  showPaymentKeyboard.value = false;
  showPaymentPasswordDialog.value = false;
}

function isAmountUnavailable(amount: string) {
  if (!config.value) return true;
  const fee = multiplyMoneyByPercentage(amount, config.value.feeRate);
  return (
    compareMoneyStrings(amount, availableBalance.value) > 0 ||
    compareMoneyStrings(amount, fee) <= 0
  );
}

function restoreSelections(
  nextAccounts: FinanceApi.WithdrawalAccount[],
  nextAmounts: string[],
) {
  selectedAccountId.value = nextAccounts.some(
    ({ id }) => id === selectedAccountId.value,
  )
    ? selectedAccountId.value
    : nextAccounts[0]?.id;
  selectedAmount.value = nextAmounts.includes(selectedAmount.value)
    ? selectedAmount.value
    : (nextAmounts[0] ?? '0.00');
}

async function loadData(refresh = false) {
  if (dataLoading.value) return;
  dataLoading.value = true;
  refreshing.value = refresh;
  dataError.value = false;
  try {
    const [nextConfig, nextAccounts] = await Promise.all([
      getWithdrawalConfig(),
      getWithdrawalAccounts(),
      auth.getUserInfo(),
    ]);
    config.value = nextConfig;
    accounts.value = nextAccounts.filter(({ available }) => available);
    restoreSelections(accounts.value, nextConfig.amounts);
  } catch {
    dataError.value = true;
  } finally {
    dataLoading.value = false;
    refreshing.value = false;
  }
}

async function submitVerifiedWithdrawal() {
  if (
    paymentPassword.value.length !== 6 ||
    submitting.value ||
    !selectedAccountId.value ||
    !canSubmit.value
  ) {
    return;
  }

  submitting.value = true;
  showPaymentKeyboard.value = false;
  const secret = paymentPassword.value;
  let submitted = false;
  let transportUnknown = false;
  try {
    await submitWithdrawal({
      accountId: selectedAccountId.value,
      amount: selectedAmount.value,
      paymentPassword: secret,
    });
    submitted = true;
  } catch (error: unknown) {
    transportUnknown = axios.isAxiosError(error) && !error.response;
    if (!transportUnknown) {
      await loadData();
    }
  } finally {
    paymentPassword.value = '';
    showPaymentPasswordDialog.value = false;
    submitting.value = false;
  }

  if (transportUnknown) {
    showToast({ message: t('withdraw.unknownResult'), type: 'fail' });
    await router.replace({ name: 'withdraw-records' });
    return;
  }
  if (!submitted) {
    if (auth.userInfo?.paymentPasswordSet === false) {
      await router.push({ name: 'my-security-payment-password' });
    }
    return;
  }

  await auth.getUserInfo().catch(() => undefined);
  showToast({ message: t('withdraw.submitted'), type: 'success' });
  await router.replace({ name: 'withdraw-records' });
}

onMounted(() => void loadData());

watch(paymentPassword, (value) => {
  if (showPaymentPasswordDialog.value && value.length === 6) {
    void submitVerifiedWithdrawal();
  }
});
</script>

<template>
  <main class="mobile-page withdraw-page">
    <NavBar left-arrow :title="t('withdraw.title')">
      <template #right>
        <RouterLink
          class="withdraw-page__records"
          :to="{ name: 'withdraw-records' }"
          :aria-label="t('withdraw.records')"
        >
          <van-icon name="records-o" aria-hidden="true" />
        </RouterLink>
      </template>
    </NavBar>

    <van-pull-refresh v-model="refreshing" @refresh="loadData(true)">
      <div class="mobile-page__content withdraw-page__content">
        <van-loading v-if="dataLoading && !config" />
        <van-button
          v-else-if="dataError && !config"
          icon="replay"
          size="small"
          @click="loadData()"
        >
          {{ t('withdraw.retry') }}
        </van-button>
        <section
          class="withdraw-page__balance"
          :aria-label="t('withdraw.availableBalance')"
        >
          <span class="withdraw-page__balance-icon" aria-hidden="true">
            <van-icon name="balance-o" />
          </span>
          <span class="withdraw-page__balance-copy">
            <span class="withdraw-page__eyebrow">
              {{ t('withdraw.availableBalance') }}
            </span>
            <strong class="withdraw-page__balance-value">
              {{ formatMoney(availableBalance) }}
            </strong>
          </span>
          <span class="withdraw-page__currency">NGN</span>
        </section>

        <form
          class="withdraw-page__form"
          @submit.prevent="requestPaymentPassword"
        >
          <section class="withdraw-page__section">
            <h1 class="withdraw-page__section-title">
              {{ t('withdraw.payeeAccount') }}
            </h1>
            <button
              class="withdraw-page__account"
              type="button"
              @click="accountSheetOpen = true"
            >
              <span class="withdraw-page__account-icon" aria-hidden="true">
                <van-icon name="balance-o" />
              </span>
              <span class="withdraw-page__account-copy">
                <strong class="withdraw-page__account-bank">
                  {{ selectedAccount?.bankName ?? t('withdraw.selectAccount') }}
                </strong>
                <span
                  v-if="selectedAccount"
                  class="withdraw-page__account-meta"
                >
                  {{ selectedAccount.accountHolder }} ·
                  {{ selectedAccount.accountNumber }}
                </span>
              </span>
              <van-icon
                class="withdraw-page__account-arrow"
                name="arrow"
                aria-hidden="true"
              />
            </button>
          </section>

          <section class="withdraw-page__section">
            <h2 class="withdraw-page__section-title">
              {{ t('withdraw.amountOptions') }}
            </h2>
            <div
              class="withdraw-page__amount-grid"
              :aria-label="t('withdraw.amountOptions')"
              role="group"
            >
              <button
                v-for="amount in config?.amounts ?? []"
                :key="amount"
                class="withdraw-page__amount-option"
                :class="{
                  'withdraw-page__amount-option--selected':
                    amount === selectedAmount,
                }"
                type="button"
                :aria-pressed="amount === selectedAmount"
                :disabled="isAmountUnavailable(amount)"
                @click="selectedAmount = amount"
              >
                {{ formatMoney(amount) }}
              </button>
            </div>
            <van-empty
              v-if="config && config.amounts.length === 0"
              :description="t('withdraw.emptyAmounts')"
            />
          </section>

          <dl class="withdraw-page__summary">
            <div class="withdraw-page__summary-row">
              <dt>{{ t('withdraw.requestedAmount') }}</dt>
              <dd>{{ formatMoney(selectedAmount) }}</dd>
            </div>
            <div class="withdraw-page__summary-row">
              <dt>{{ t('withdraw.feeRate') }}</dt>
              <dd>
                {{
                  percentFormatter.format(Number(config?.feeRate ?? 0) / 100)
                }}
              </dd>
            </div>
            <div class="withdraw-page__summary-row">
              <dt>{{ t('withdraw.feeAmount') }}</dt>
              <dd>−{{ formatMoney(feeAmount) }}</dd>
            </div>
            <div
              class="withdraw-page__summary-row withdraw-page__summary-row--total"
            >
              <dt>{{ t('withdraw.netAmount') }}</dt>
              <dd>{{ formatMoney(netAmount) }}</dd>
            </div>
          </dl>

          <van-button
            block
            class="withdraw-page__submit"
            :disabled="!canSubmit"
            :loading="submitting"
            native-type="submit"
            type="primary"
          >
            {{ t('withdraw.submit') }}
          </van-button>
        </form>

        <section
          class="withdraw-page__notices"
          aria-labelledby="withdraw-notices"
        >
          <h2 id="withdraw-notices" class="withdraw-page__notice-title">
            {{ t('withdraw.beforeSubmitting') }}
          </h2>
          <p v-if="config" class="withdraw-page__processing-window">
            {{
              t('withdraw.processingWindow', {
                end: config.processingEnd,
                start: config.processingStart,
              })
            }}
          </p>
          <ol class="withdraw-page__notice-list">
            <li v-for="index in 5" :key="index" class="withdraw-page__notice">
              <span class="withdraw-page__notice-number" aria-hidden="true">
                {{ index }}
              </span>
              <span>{{ t(`withdraw.notices.${index - 1}`) }}</span>
            </li>
          </ol>
        </section>
      </div>
    </van-pull-refresh>

    <van-action-sheet
      v-model:show="accountSheetOpen"
      :cancel-text="t('withdraw.cancel')"
      :close-on-click-overlay="false"
      :closeable="false"
      :title="t('withdraw.selectAccount')"
      @cancel="accountSheetOpen = false"
    >
      <div class="withdraw-page__account-options">
        <button
          v-for="account in accounts"
          :key="account.id"
          class="withdraw-page__account-option"
          type="button"
          :aria-pressed="account.id === selectedAccountId"
          @click="selectAccount(account.id)"
        >
          <span class="withdraw-page__account-option-copy">
            <strong>
              {{ account.bankName }}
            </strong>
            <span class="withdraw-page__account-identity">
              {{ account.accountHolder }} · {{ account.accountNumber }}
            </span>
          </span>
          <van-icon
            v-if="account.id === selectedAccountId"
            class="withdraw-page__account-check"
            name="success"
            aria-hidden="true"
          />
        </button>
      </div>
      <van-empty
        v-if="accounts.length === 0"
        :description="t('withdraw.emptyAccounts')"
      />
    </van-action-sheet>

    <van-dialog
      v-model:show="showPaymentPasswordDialog"
      class="withdraw-page__verification-dialog"
      :cancel-button-text="t('withdraw.cancel')"
      show-cancel-button
      :show-confirm-button="false"
      :title="t('withdraw.paymentPassword')"
      @cancel="cancelPaymentPassword"
    >
      <div class="withdraw-page__verification">
        <p class="withdraw-page__verification-copy">
          {{ t('withdraw.paymentPasswordPrompt') }}
        </p>
        <div
          class="withdraw-page__pin-control"
          role="button"
          tabindex="0"
          :aria-label="`${t('withdraw.paymentPassword')} ${paymentPassword.length}/6`"
          @click="showPaymentKeyboard = true"
          @keydown.enter.prevent="showPaymentKeyboard = true"
          @keydown.space.prevent="showPaymentKeyboard = true"
        >
          <van-password-input
            class="withdraw-page__pin"
            :focused="showPaymentKeyboard"
            :value="paymentPassword"
            @focus="showPaymentKeyboard = true"
          />
        </div>
      </div>
    </van-dialog>

    <van-number-keyboard
      v-model="paymentPassword"
      class="withdraw-page__keyboard"
      :maxlength="6"
      :show="showPaymentPasswordDialog && showPaymentKeyboard"
      :title="t('withdraw.paymentPassword')"
      :z-index="2100"
      @blur="showPaymentKeyboard = false"
    />
  </main>
</template>

<style scoped lang="scss">
.withdraw-page {
  &__records {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    margin-right: calc(0px - var(--van-padding-md));
    font-size: 23px;
    color: var(--van-nav-bar-icon-color);
  }

  &__content,
  &__form,
  &__section,
  &__notices {
    display: grid;
  }

  &__content {
    gap: 24px;
  }

  &__balance {
    display: grid;
    grid-template-columns: 44px minmax(0, 1fr) auto;
    gap: 12px;
    align-items: center;
    padding: 4px 0 20px;
    border-bottom: 1px solid var(--color-border);
  }

  &__balance-icon,
  &__account-icon {
    display: grid;
    place-items: center;
    color: var(--color-on-primary);
    background: var(--color-accent);
    border-radius: 8px;
  }

  &__balance-icon {
    width: 44px;
    height: 44px;
    font-size: 22px;
  }

  &__balance-copy,
  &__account-copy,
  &__account-option-copy {
    display: grid;
    min-width: 0;
  }

  &__eyebrow {
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);
  }

  &__balance-value {
    margin-top: 2px;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 24px;
    font-variant-numeric: tabular-nums;
    line-height: 32px;
    white-space: nowrap;
  }

  &__currency {
    align-self: end;
    padding-bottom: 5px;
    font-size: 11px;
    font-weight: 700;
    color: var(--color-success);
  }

  &__form {
    gap: 24px;
  }

  &__section {
    gap: 12px;
  }

  &__section-title,
  &__notice-title {
    margin: 0;
    font-size: 15px;
    font-weight: 650;
    line-height: 22px;
    letter-spacing: 0;
  }

  &__account {
    display: grid;
    grid-template-columns: 38px minmax(0, 1fr) 20px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 72px;
    padding: 12px 14px;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__account-icon {
    width: 38px;
    height: 38px;
    font-size: 19px;
  }

  &__account-bank {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    line-height: 20px;
    white-space: nowrap;
  }

  &__account-meta,
  &__account-option-copy span {
    margin-top: 3px;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);
    white-space: nowrap;
  }

  &__account-arrow {
    justify-self: end;
    color: var(--color-text-2);
  }

  &__amount-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  &__amount-option {
    min-width: 0;
    min-height: 48px;
    padding: 8px 6px;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
    color: var(--color-text);
    white-space: nowrap;
    cursor: pointer;
    background: var(--color-surface-alt);
    border: 1px solid transparent;
    border-radius: 8px;

    &--selected {
      color: var(--color-on-primary);
      background: var(--color-primary);
      border-color: var(--color-primary);
    }

    &:disabled {
      color: var(--color-text-3);
      cursor: not-allowed;
      background: var(--color-surface);
      border-color: var(--color-border);
      opacity: 0.62;
    }
  }

  &__summary {
    margin: 0;
    border-top: 1px solid var(--color-border);
    border-bottom: 1px solid var(--color-border);
  }

  &__summary-row {
    display: flex;
    gap: 16px;
    align-items: center;
    justify-content: space-between;
    min-height: 44px;
    font-size: 13px;
    line-height: 20px;

    & + & {
      border-top: 1px solid var(--color-border);
    }

    dt {
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-weight: 650;
      font-variant-numeric: tabular-nums;
      text-align: right;
    }

    &--total {
      min-height: 52px;

      dt,
      dd {
        color: var(--color-success);
      }

      dd {
        font-size: 18px;
      }
    }
  }

  &__submit {
    min-height: 50px;
    font-weight: 700;
    border-radius: 8px;
  }

  &__verification {
    padding: 14px 16px 20px;
  }

  &__verification-copy {
    margin: 0 0 16px;
    font-size: 13px;
    line-height: 20px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__pin-control {
    border-radius: 8px;
  }

  :deep(.van-password-input.withdraw-page__pin) {
    margin: 0;
  }

  :deep(.withdraw-page__pin .van-password-input__security) {
    overflow: hidden;
    border-radius: 8px;
  }

  &__notices {
    gap: 12px;
    padding-top: 4px;
  }

  &__notice-list {
    display: grid;
    gap: 11px;
    padding: 16px 0 0;
    margin: 0;
    list-style: none;
    border-top: 1px solid var(--color-border);
  }

  &__notice {
    display: grid;
    grid-template-columns: 24px minmax(0, 1fr);
    gap: 10px;
    align-items: start;
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);
  }

  &__notice-number {
    display: grid;
    place-items: center;
    width: 24px;
    height: 24px;
    font-size: 11px;
    font-weight: 700;
    color: var(--color-warning);
    background: color-mix(in srgb, var(--color-warning) 12%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-warning) 28%, transparent);
    border-radius: 50%;
  }

  &__account-options {
    display: grid;
    padding: 0 16px max(16px, env(safe-area-inset-bottom));
  }

  &__account-option {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 20px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 68px;
    padding: 12px 0;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: transparent;
    border: 0;
    border-bottom: 1px solid var(--color-border);
  }

  &__account-check {
    justify-self: end;
    color: var(--color-success);
  }

  &__account:focus-visible,
  &__amount-option:focus-visible,
  &__account-option:focus-visible,
  &__pin-control:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }
}

:global(.withdraw-page__verification-dialog) {
  --van-dialog-radius: 8px;
  --van-dialog-width: min(360px, calc(100vw - 32px));

  top: auto;
  bottom: calc(348px + env(safe-area-inset-bottom));
  transform: none;
}

:global(.van-number-keyboard.withdraw-page__keyboard) {
  right: 0;
  width: min(100%, var(--mobile-page-width));
  margin: 0 auto;
}

@media (max-width: 359px) {
  .withdraw-page {
    &__content {
      gap: 20px;
      padding-right: 12px;
      padding-left: 12px;
    }

    &__form {
      gap: 20px;
    }

    &__amount-grid {
      gap: 8px;
    }

    &__amount-option {
      font-size: 13px;
    }
  }
}
</style>
