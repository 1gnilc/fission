<script setup lang="ts">
import type { ComputeWallet } from '#/api/core';

import { computed, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatNairaString, subtractMoneyStrings } from '#/utils/money';

const props = defineProps<{ wallet: ComputeWallet }>();
const show = defineModel<boolean>('show', { default: false });
const { t, locale } = useI18n();
const scrollElement = ref<HTMLElement>();
const tiers = computed(() =>
  props.wallet.earningTiers.map((tier, index) => {
    const next = props.wallet.earningTiers[index + 1]?.minimumBalance;
    return {
      ...tier,
      // Wallet amounts and thresholds use cents; show the inclusive end of each range.
      upperBalance: next ? subtractMoneyStrings(next, '0.01') : undefined,
      current: tier.minimumBalance === props.wallet.currentTierMinimumBalance,
    };
  }),
);
function money(value: string) {
  return formatNairaString(value, locale.value);
}
function range(minimum: string, maximum?: string) {
  return maximum === undefined
    ? t('computeWallet.tierFrom', { amount: money(minimum) })
    : t('computeWallet.tierRange', {
        minimum: money(minimum),
        maximum: money(maximum),
      });
}
function revealCurrentTier() {
  const scroll = scrollElement.value;
  const current = scroll?.querySelector('.earning-tier--current');
  if (!scroll || !current) return;
  const row = current.getBoundingClientRect();
  const viewport = scroll.getBoundingClientRect();
  const headerHeight =
    scroll.querySelector('thead')?.getBoundingClientRect().height ?? 0;
  if (row.bottom > viewport.bottom)
    scroll.scrollTop += row.bottom - viewport.bottom + 8;
  else if (row.top < viewport.top + headerHeight)
    scroll.scrollTop += row.top - viewport.top - headerHeight - 4;
}
</script>

<template>
  <van-popup
    v-model:show="show"
    position="bottom"
    round
    safe-area-inset-bottom
    class="earning-tier-sheet"
    :aria-label="t('computeWallet.tiersTitle')"
    @opened="revealCurrentTier"
  >
    <section class="earning-tier-sheet__content">
      <header class="earning-tier-sheet__header">
        <h2>{{ t('computeWallet.tiersTitle') }}</h2>
        <button
          class="earning-tier-sheet__close"
          type="button"
          :aria-label="t('computeWallet.closeTiers')"
          @click="show = false"
        >
          <van-icon name="cross" aria-hidden="true" />
        </button>
      </header>
      <p class="earning-tier-sheet__balance">
        <span>{{ t('computeWallet.tierBalance') }}</span>
        <strong>{{ money(wallet.balance) }}</strong>
      </p>
      <div ref="scrollElement" class="earning-tier-sheet__scroll">
        <p
          v-if="wallet.currentTierMinimumBalance === null"
          class="earning-tier-sheet__empty"
          role="status"
        >
          {{ t('computeWallet.noMatchedTier') }}
        </p>
        <table
          v-if="tiers.length"
          class="earning-tier-sheet__table"
          :aria-label="t('computeWallet.tiersTitle')"
        >
          <thead>
            <tr>
              <th scope="col">{{ t('computeWallet.tierBalance') }}</th>
              <th scope="col">{{ t('computeWallet.tierRate') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="tier in tiers"
              :key="tier.minimumBalance"
              class="earning-tier"
              :class="{ 'earning-tier--current': tier.current }"
              :aria-current="tier.current ? 'true' : undefined"
            >
              <td class="earning-tier__range">
                {{ range(tier.minimumBalance, tier.upperBalance) }}
              </td>
              <td class="earning-tier__rate">
                <van-icon
                  v-if="tier.current"
                  name="success"
                  aria-hidden="true"
                />
                <span v-if="tier.current" class="sr-only">{{
                  t('computeWallet.currentTier')
                }}</span>
                <strong>{{ tier.dailyEarningRate }}%</strong>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </van-popup>
</template>

<style scoped lang="scss">
.earning-tier-sheet {
  --tier-edge: color-mix(in srgb, var(--color-border) 55%, transparent);

  overflow: hidden;
  color: var(--color-text);
  background: var(--color-surface-solid);

  &__content {
    display: flex;
    flex-direction: column;
    max-height: min(80dvh, 680px);
    padding: 12px 20px 20px;
  }

  &__header {
    display: flex;
    flex-shrink: 0;
    gap: 12px;
    align-items: center;
    justify-content: space-between;

    h2 {
      margin: 0;
      font-size: 22px;
      font-weight: 600;
      line-height: 1.3;
      letter-spacing: -0.02em;
      text-wrap: balance;
    }
  }

  &__close {
    display: inline-grid;
    flex-shrink: 0;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    font-size: 20px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 50%;

    &:hover {
      background: var(--color-recessed);
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__balance {
    display: flex;
    flex-shrink: 0;
    flex-wrap: wrap;
    gap: 4px 12px;
    align-items: baseline;
    justify-content: space-between;
    padding: 8px 0 14px;
    margin: 0;
    font-size: 13px;
    line-height: 1.5;
    color: var(--color-text-2);
    border-bottom: 1px solid var(--tier-edge);

    strong {
      max-width: 100%;
      font-size: 14px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      color: var(--color-text);
      overflow-wrap: anywhere;
    }
  }

  &__scroll {
    min-height: 0;
    overflow: auto;
    overscroll-behavior: contain;
    scrollbar-color: var(--color-border) transparent;
    scrollbar-width: thin;
  }

  &__empty {
    margin: 18px 0 8px;
    font-size: 14px;
    line-height: 1.6;
    color: var(--color-text-2);
  }

  &__table {
    width: 100%;
    table-layout: fixed;
    border-spacing: 0;
    border-collapse: separate;

    th {
      position: sticky;
      top: 0;
      z-index: 1;
      padding: 12px 8px 8px;
      font-size: 12px;
      font-weight: 500;
      line-height: 1.4;
      color: var(--color-text-2);
      text-align: left;
      background: var(--color-surface-solid);
    }

    th:first-child {
      width: 66%;
    }

    th:last-child {
      text-align: right;
    }
  }
}

.earning-tier {
  td {
    padding: 14px 8px;
    font-size: 14px;
    line-height: 1.5;
    vertical-align: middle;
    border-bottom: 1px solid var(--tier-edge);
  }

  td:first-child {
    border-radius: 8px 0 0 8px;
  }

  td:last-child {
    border-radius: 0 8px 8px 0;
  }

  &__range {
    overflow-wrap: anywhere;
  }

  &__rate {
    text-align: right;
    white-space: nowrap;

    strong {
      font-size: 16px;
      font-weight: 550;
      font-variant-numeric: tabular-nums;
    }

    .van-icon {
      margin-right: 4px;
      font-size: 13px;
      color: var(--color-primary);
    }
  }

  &--current {
    td {
      background: color-mix(
        in srgb,
        var(--color-primary) 9%,
        var(--color-surface-solid)
      );
      border-color: transparent;
    }
  }
}
</style>
