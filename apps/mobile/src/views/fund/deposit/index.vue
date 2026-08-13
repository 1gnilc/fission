<script setup lang="ts">
import { computed, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

interface DepositAmountOption {
  amount: number;
  gift: number;
}

interface DepositChannel {
  id: string;
  title: string;
}

const AVAILABLE_BALANCE = 1000;
const depositAmountOptions: DepositAmountOption[] = [
  { amount: 3000, gift: 0 },
  { amount: 10_000, gift: 0 },
  { amount: 30_000, gift: 0 },
  { amount: 90_000, gift: 0 },
  { amount: 250_000, gift: 0 },
  { amount: 800_000, gift: 0 },
  { amount: 2_000_000, gift: 0 },
  { amount: 3_000_000, gift: 0 },
  { amount: 4_000_000, gift: 0 },
  { amount: 5_000_000, gift: 0 },
];
const depositChannels: DepositChannel[] = [
  { id: 'pay-4', title: 'Pay 4' },
  { id: 'pay-5', title: 'Pay 5' },
  { id: 'pay-1', title: 'Pay 1' },
  { id: 'pay-9', title: 'Pay 9' },
  { id: 'pay-8', title: 'Pay 8' },
];

const { locale, t } = useI18n();
const selectedAmount = ref(depositAmountOptions[0]?.amount ?? 0);
const selectedChannelId = ref(depositChannels[0]?.id ?? '');
const selectedOption = computed(() =>
  depositAmountOptions.find(({ amount }) => amount === selectedAmount.value),
);
const selectedChannel = computed(() =>
  depositChannels.find(({ id }) => id === selectedChannelId.value),
);
const depositCredit = computed(
  () => (selectedOption.value?.amount ?? 0) + (selectedOption.value?.gift ?? 0),
);
const canSubmit = computed(
  () => Boolean(selectedOption.value) && Boolean(selectedChannel.value),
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

function formatMoney(amount: number) {
  return moneyFormatter.value.format(amount);
}

function submitDeposit() {
  if (!canSubmit.value) return;

  showToast({ message: t('deposit.submitUnavailable'), type: 'fail' });
}
</script>

<template>
  <main class="mobile-page deposit-page">
    <NavBar left-arrow :title="t('deposit.title')" />

    <form
      class="mobile-page__content deposit-page__content"
      @submit.prevent="submitDeposit"
    >
      <section
        class="deposit-page__balance"
        :aria-label="t('deposit.availableBalance')"
      >
        <span class="deposit-page__balance-icon" aria-hidden="true">
          <van-icon name="balance-o" />
        </span>
        <span class="deposit-page__balance-copy">
          <span class="deposit-page__eyebrow">
            {{ t('deposit.availableBalance') }}
          </span>
          <strong class="deposit-page__balance-value">
            {{ formatMoney(AVAILABLE_BALANCE) }}
          </strong>
        </span>
        <span class="deposit-page__currency">NGN</span>
      </section>

      <section class="deposit-page__section">
        <h1 class="deposit-page__section-title">
          {{ t('deposit.amountOptions') }}
        </h1>
        <div
          class="deposit-page__amount-grid"
          :aria-label="t('deposit.amountOptions')"
          role="group"
        >
          <button
            v-for="option in depositAmountOptions"
            :key="option.amount"
            class="deposit-page__amount-option"
            :class="{
              'deposit-page__amount-option--selected':
                option.amount === selectedAmount,
            }"
            type="button"
            :aria-pressed="option.amount === selectedAmount"
            @click="selectedAmount = option.amount"
          >
            <strong>{{ formatMoney(option.amount) }}</strong>
            <span v-if="option.gift > 0">
              {{ t('deposit.giftValue', { amount: formatMoney(option.gift) }) }}
            </span>
          </button>
        </div>
      </section>

      <section class="deposit-page__section">
        <h2 class="deposit-page__section-title">
          {{ t('deposit.paymentChannel') }}
        </h2>
        <div
          class="deposit-page__channels"
          :aria-label="t('deposit.paymentChannel')"
          role="radiogroup"
        >
          <button
            v-for="channel in depositChannels"
            :key="channel.id"
            class="deposit-page__channel"
            :class="{
              'deposit-page__channel--selected':
                channel.id === selectedChannelId,
            }"
            type="button"
            role="radio"
            :aria-checked="channel.id === selectedChannelId"
            @click="selectedChannelId = channel.id"
          >
            <span class="deposit-page__channel-icon" aria-hidden="true">
              <van-icon name="credit-pay" />
            </span>
            <strong class="deposit-page__channel-title">
              {{ channel.title }}
            </strong>
            <span class="deposit-page__channel-indicator" aria-hidden="true">
              <van-icon
                :name="channel.id === selectedChannelId ? 'success' : 'circle'"
              />
            </span>
          </button>
        </div>
      </section>

      <dl class="deposit-page__summary">
        <div class="deposit-page__summary-row">
          <dt>{{ t('deposit.principal') }}</dt>
          <dd>{{ formatMoney(selectedOption?.amount ?? 0) }}</dd>
        </div>
        <div class="deposit-page__summary-row">
          <dt>{{ t('deposit.gift') }}</dt>
          <dd>+{{ formatMoney(selectedOption?.gift ?? 0) }}</dd>
        </div>
        <div class="deposit-page__summary-row deposit-page__summary-row--total">
          <dt>{{ t('deposit.credit') }}</dt>
          <dd>{{ formatMoney(depositCredit) }}</dd>
        </div>
      </dl>

      <div class="deposit-page__action">
        <van-button
          block
          class="deposit-page__submit"
          :disabled="!canSubmit"
          native-type="submit"
          type="primary"
        >
          {{ t('deposit.submit') }}
        </van-button>
      </div>
    </form>
  </main>
</template>

<style scoped lang="scss">
.deposit-page {
  &__content,
  &__section,
  &__channels {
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
  &__channel-icon {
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

  &__balance-copy {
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

  &__section {
    gap: 12px;
  }

  &__section-title {
    margin: 0;
    font-size: 15px;
    font-weight: 650;
    line-height: 22px;
    letter-spacing: 0;
  }

  &__amount-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  &__amount-option {
    display: grid;
    gap: 3px;
    place-items: center;
    min-width: 0;
    min-height: 48px;
    padding: 8px 6px;
    overflow: hidden;
    font-variant-numeric: tabular-nums;
    color: var(--color-text);
    cursor: pointer;
    background: var(--color-surface-alt);
    border: 1px solid transparent;
    border-radius: 8px;

    strong {
      max-width: 100%;
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 14px;
      line-height: 20px;
      white-space: nowrap;
    }

    span {
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 11px;
      line-height: 16px;
      white-space: nowrap;
    }

    &--selected {
      color: var(--color-on-primary);
      background: var(--color-primary);
      border-color: var(--color-primary);
    }
  }

  &__channels {
    gap: 8px;
  }

  &__channel {
    display: grid;
    grid-template-columns: 38px minmax(0, 1fr) 22px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 62px;
    padding: 11px 14px;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;

    &--selected {
      background: color-mix(in srgb, var(--color-accent) 14%, transparent);
      border-color: var(--color-accent);
    }
  }

  &__channel-icon {
    width: 38px;
    height: 38px;
    font-size: 19px;
  }

  &__channel-title {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    line-height: 20px;
    white-space: nowrap;
  }

  &__channel-indicator {
    justify-self: end;
    font-size: 19px;
    color: var(--color-text-3);
  }

  &__channel--selected &__channel-indicator {
    color: var(--color-success);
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

  &__action {
    position: sticky;
    bottom: 0;
    z-index: 1;
    padding: 10px 0 max(10px, env(safe-area-inset-bottom));
    margin: -10px 0 calc(0px - max(10px, env(safe-area-inset-bottom)));
    background: var(--color-canvas);
    border-top: 1px solid var(--color-border);
  }

  &__submit {
    min-height: 50px;
    font-weight: 700;
    border-radius: 8px;
  }

  &__amount-option:focus-visible,
  &__channel:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }
}

@media (max-width: 359px) {
  .deposit-page {
    &__content {
      gap: 20px;
      padding-right: 12px;
      padding-left: 12px;
    }

    &__amount-grid {
      gap: 8px;
    }

    &__amount-option strong {
      font-size: 13px;
    }
  }
}
</style>
