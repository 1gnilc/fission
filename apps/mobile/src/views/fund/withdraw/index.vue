<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

import { bankOptions, savedBankAccounts } from '../bank-account/model';

const AVAILABLE_BALANCE = 1000;
const WITHDRAWAL_FEE_RATE = 0.25;
const withdrawalAmountOptions = [
  1000, 3000, 5000, 10_000, 30_000, 50_000, 100_000, 300_000, 500_000,
  1_000_000,
];

const { locale, t } = useI18n();
const accountSheetOpen = ref(false);
const paymentPassword = ref('');
const selectedAccountId = ref(savedBankAccounts[0]?.id);
const selectedAmount = ref(withdrawalAmountOptions[0] ?? 0);
const showPaymentKeyboard = ref(false);
const showPaymentPasswordDialog = ref(false);
const selectedAccount = computed(() =>
  savedBankAccounts.find(({ id }) => id === selectedAccountId.value),
);
const selectedBank = computed(() =>
  bankOptions.find(({ code }) => code === selectedAccount.value?.bankCode),
);
const feeAmount = computed(() => selectedAmount.value * WITHDRAWAL_FEE_RATE);
const netAmount = computed(() => selectedAmount.value - feeAmount.value);
const canSubmit = computed(
  () =>
    Boolean(selectedAccount.value) && selectedAmount.value <= AVAILABLE_BALANCE,
);
const moneyFormatter = computed(
  () =>
    new Intl.NumberFormat(locale.value, {
      currency: 'NGN',
      currencyDisplay: 'narrowSymbol',
      minimumFractionDigits: 2,
      style: 'currency',
    }),
);
const percentFormatter = computed(
  () =>
    new Intl.NumberFormat(locale.value, {
      maximumFractionDigits: 0,
      style: 'percent',
    }),
);

function formatMoney(amount: number) {
  return moneyFormatter.value.format(amount);
}

function selectAccount(accountId: number) {
  selectedAccountId.value = accountId;
  accountSheetOpen.value = false;
}

function requestPaymentPassword() {
  if (!canSubmit.value) return;

  paymentPassword.value = '';
  showPaymentPasswordDialog.value = true;
  showPaymentKeyboard.value = true;
}

function cancelPaymentPassword() {
  paymentPassword.value = '';
  showPaymentKeyboard.value = false;
  showPaymentPasswordDialog.value = false;
}

function submitVerifiedWithdrawal() {
  if (paymentPassword.value.length !== 6) return;

  paymentPassword.value = '';
  showPaymentKeyboard.value = false;
  showPaymentPasswordDialog.value = false;
  showToast({ message: t('withdraw.submitUnavailable'), type: 'fail' });
}

watch(paymentPassword, (value) => {
  if (showPaymentPasswordDialog.value && value.length === 6) {
    submitVerifiedWithdrawal();
  }
});
</script>

<template>
  <main class="mobile-page withdraw-page">
    <NavBar left-arrow :title="t('withdraw.title')" />

    <div class="mobile-page__content withdraw-page__content">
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
            {{ formatMoney(AVAILABLE_BALANCE) }}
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
                {{ selectedBank?.name ?? t('withdraw.selectAccount') }}
              </strong>
              <span v-if="selectedAccount" class="withdraw-page__account-meta">
                {{ selectedAccount.holder }} ·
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
              v-for="amount in withdrawalAmountOptions"
              :key="amount"
              class="withdraw-page__amount-option"
              :class="{
                'withdraw-page__amount-option--selected':
                  amount === selectedAmount,
              }"
              type="button"
              :aria-pressed="amount === selectedAmount"
              :disabled="amount > AVAILABLE_BALANCE"
              @click="selectedAmount = amount"
            >
              {{ formatMoney(amount) }}
            </button>
          </div>
        </section>

        <dl class="withdraw-page__summary">
          <div class="withdraw-page__summary-row">
            <dt>{{ t('withdraw.requestedAmount') }}</dt>
            <dd>{{ formatMoney(selectedAmount) }}</dd>
          </div>
          <div class="withdraw-page__summary-row">
            <dt>{{ t('withdraw.feeRate') }}</dt>
            <dd>{{ percentFormatter.format(WITHDRAWAL_FEE_RATE) }}</dd>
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
          v-for="account in savedBankAccounts"
          :key="account.id"
          class="withdraw-page__account-option"
          type="button"
          :aria-pressed="account.id === selectedAccountId"
          @click="selectAccount(account.id)"
        >
          <span class="withdraw-page__account-option-copy">
            <strong>
              {{
                bankOptions.find(({ code }) => code === account.bankCode)
                  ?.name ?? account.bankCode
              }}
            </strong>
            <span>{{ account.holder }} · {{ account.accountNumber }}</span>
          </span>
          <van-icon
            v-if="account.id === selectedAccountId"
            class="withdraw-page__account-check"
            name="success"
            aria-hidden="true"
          />
        </button>
      </div>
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
