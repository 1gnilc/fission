<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { useI18n } from 'vue-i18n';

import { formatPrizeAmount, lotteryTierMessageKeys } from '../presentation';

withDefaults(defineProps<{ catalog?: boolean; prizes: LotteryApi.Prize[] }>(), {
  catalog: false,
});
const { t, locale } = useI18n();
</script>

<template>
  <ol class="lottery-prizes" :class="{ 'lottery-prizes--catalog': catalog }">
    <li v-for="prize in prizes" :key="prize.tier" class="lottery-prizes__item">
      <span class="lottery-prizes__rank" aria-hidden="true">{{
        catalog ? String(prize.tier).padStart(2, '0') : prize.tier
      }}</span>
      <i18n-t
        keypath="lottery.prizeSummary"
        scope="global"
        tag="p"
        :plural="prize.slotCount"
      >
        <template #tier>{{ t(lotteryTierMessageKeys[prize.tier]) }}</template>
        <template #count>{{ prize.slotCount }}</template>
        <template #amount>
          <strong>{{ formatPrizeAmount(prize.amount, locale) }}</strong>
        </template>
      </i18n-t>
      <van-icon
        v-if="catalog"
        :name="prize.tier <= 3 ? 'gift-o' : 'coupon-o'"
        aria-hidden="true"
      />
    </li>
  </ol>
</template>

<style scoped lang="scss">
.lottery-prizes {
  padding: 0;
  margin: 0;
  list-style: none;

  &__item {
    display: flex;
    gap: 12px;
    align-items: center;
    min-height: 58px;
    padding: 14px 0;
    border-top: 1px solid var(--color-edge);
  }

  &__rank {
    display: grid;
    flex-shrink: 0;
    place-items: center;
    width: 28px;
    height: 28px;
    font-size: 12px;
    color: var(--color-text-2);
    border: 1px solid var(--color-edge);
    border-radius: 50%;
  }

  &__item p {
    flex: 1;
    margin: 0;
    font-size: 14px;
    font-variant-numeric: tabular-nums;
    line-height: 1.65;
    overflow-wrap: anywhere;
  }

  &__item strong {
    font-weight: 600;
    color: var(--color-primary);
  }

  &__item:first-child strong,
  &__item:first-child &__rank {
    color: var(--color-warning);
  }

  &--catalog &__item {
    padding: 18px 0;
    border-top: 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &--catalog &__rank {
    width: 20px;
    font-size: 13px;
    border: 0;
    border-radius: 0;
  }

  &--catalog &__item strong {
    font-weight: inherit;
    color: inherit;
  }

  &--catalog &__item:first-child p {
    font-size: 17px;
    font-weight: 550;
    color: var(--color-warning);
  }

  &__item > .van-icon {
    font-size: 19px;
    color: var(--color-primary);
  }
}
</style>
