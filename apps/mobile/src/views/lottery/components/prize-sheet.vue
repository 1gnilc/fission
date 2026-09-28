<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { useI18n } from 'vue-i18n';

import { formatPrizeAmount, lotteryTierMessageKeys } from '../presentation';

defineProps<{ prize?: LotteryApi.Prize }>();
const show = defineModel<boolean>('show', { default: false });
const { t, locale } = useI18n();
</script>

<template>
  <van-popup
    v-model:show="show"
    class="lottery-prize-sheet"
    position="bottom"
    round
    safe-area-inset-bottom
    teleport="body"
    :aria-label="t('lottery.prizes')"
  >
    <button
      class="lottery-screen__close"
      type="button"
      :aria-label="t('lottery.close')"
      @click="show = false"
    >
      <van-icon name="cross" aria-hidden="true" />
    </button>
    <template v-if="prize">
      <van-icon
        class="lottery-prize-sheet__icon"
        name="gift-o"
        aria-hidden="true"
      />
      <h2>
        {{ t('lottery.tier', { tier: t(lotteryTierMessageKeys[prize.tier]) }) }}
      </h2>
      <p>
        {{
          t(
            'lottery.prizeSummary',
            {
              tier: t(lotteryTierMessageKeys[prize.tier]),
              count: prize.slotCount,
              amount: formatPrizeAmount(prize.amount, locale),
            },
            prize.slotCount,
          )
        }}
      </p>
      <p class="lottery-prize-sheet__hint">{{ t('lottery.prizeHint') }}</p>
      <van-button
        block
        type="primary"
        to="/lottery/rewards"
        @click="show = false"
      >
        {{ t('lottery.allPrizes') }}
      </van-button>
    </template>
  </van-popup>
</template>

<style scoped lang="scss">
.lottery-prize-sheet {
  left: max(0px, calc((100vw - var(--mobile-page-width)) / 2));
  width: 100%;
  max-width: var(--mobile-page-width);
  padding: 34px 22px calc(24px + env(safe-area-inset-bottom));
  color: var(--color-text);
  text-align: center;
  background: var(--color-surface-solid);

  &__icon {
    font-size: 44px;
    color: var(--color-warning);
  }

  h2 {
    margin: 14px 0;
    font-size: 22px;
  }

  p {
    line-height: 1.7;
  }

  &__hint {
    margin-bottom: 24px;
    font-size: 13px;
    color: var(--color-text-2);
  }
}
</style>
