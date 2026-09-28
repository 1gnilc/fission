<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { useI18n } from 'vue-i18n';

import { lotteryTierMessageKeys } from '../presentation';

defineProps<{ prizes: LotteryApi.Prize[] }>();
defineEmits<{ select: [prize: LotteryApi.Prize] }>();
const { t } = useI18n();
</script>

<template>
  <div class="lottery-wheel" :aria-label="t('lottery.explorePrizes')">
    <div class="lottery-wheel__ring"></div>
    <button
      v-for="(prize, index) in prizes"
      :key="prize.tier"
      class="lottery-wheel__prize"
      type="button"
      :style="{ '--prize-angle': `${(index * 360) / prizes.length}deg` }"
      :aria-label="
        t('lottery.viewPrize', { tier: t(lotteryTierMessageKeys[prize.tier]) })
      "
      @click="$emit('select', prize)"
    >
      {{ t(lotteryTierMessageKeys[prize.tier]) }}
    </button>
    <RouterLink class="lottery-wheel__center" to="/lottery/rewards">
      <van-icon name="gift-o" aria-hidden="true" />
      <strong>{{ t('lottery.prizeCount', { count: prizes.length }) }}</strong>
      <span>{{ t('lottery.explore') }}</span>
    </RouterLink>
  </div>
</template>

<style scoped lang="scss">
.lottery-wheel {
  position: relative;
  width: 236px;
  height: 236px;
  margin: 18px auto 10px;
  background: repeating-conic-gradient(
    from -18deg,
    var(--color-surface) 0deg 36deg,
    var(--color-field) 36deg 72deg
  );
  border: 1px solid var(--color-border);
  border-radius: 50%;
  box-shadow:
    inset 0 0 0 7px var(--color-nav),
    0 12px 28px #0002;

  &__ring {
    position: absolute;
    inset: 13px;
    pointer-events: none;
    border: 1px solid var(--color-border);
    border-radius: 50%;
  }

  &__prize {
    position: absolute;
    top: calc(50% - 22px);
    left: calc(50% - 22px);
    z-index: 2;
    width: 44px;
    height: 44px;
    padding: 0;
    font-size: 11px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 50%;
  }

  &__prize,
  &__prize:active {
    transform: rotate(var(--prize-angle)) translateY(-88px)
      rotate(calc(-1 * var(--prize-angle)));
  }

  &__prize:hover {
    background: var(--color-recessed);
  }

  &__prize:focus-visible {
    outline: 2px solid var(--color-primary);
    outline-offset: 2px;
  }

  &__center {
    position: absolute;
    inset: 69px;
    display: flex;
    flex-direction: column;
    gap: 3px;
    align-items: center;
    justify-content: center;
    color: var(--color-on-primary);
    background: var(--color-primary);
    border-radius: 50%;
  }

  &__center .van-icon {
    font-size: 24px;
  }

  &__center strong {
    font-size: 13px;
    font-weight: 600;
  }

  &__center span {
    font-size: 10px;
  }
}
</style>
