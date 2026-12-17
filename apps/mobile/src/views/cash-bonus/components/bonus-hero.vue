<script setup lang="ts">
import giftImage from '#/assets/images/cash-bonus/naira-gift.webp';

withDefaults(
  defineProps<{
    amount: string;
    heading?: boolean;
    label: string;
    layout?: 'banner' | 'centered' | 'wide';
  }>(),
  {
    layout: 'centered',
  },
);
</script>

<template>
  <component
    :is="layout === 'banner' ? 'span' : 'div'"
    class="cash-bonus-hero"
    :class="`cash-bonus-hero--${layout}`"
  >
    <img
      class="cash-bonus-hero__gift"
      :src="giftImage"
      width="640"
      height="640"
      alt=""
    />
    <component
      :is="layout === 'banner' ? 'span' : 'header'"
      class="cash-bonus-hero__copy"
    >
      <component :is="heading ? 'h1' : 'span'" class="cash-bonus-hero__heading">
        <span class="cash-bonus-hero__label">{{ label }}</span>
        <strong class="cash-bonus-hero__amount">{{ amount }}</strong>
      </component>
    </component>
    <component
      :is="layout === 'banner' ? 'span' : 'div'"
      v-if="$slots.default"
      class="cash-bonus-hero__body"
    >
      <slot></slot>
    </component>
  </component>
</template>

<style scoped lang="scss">
.cash-bonus-hero {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 14px;
  width: 100%;
  min-width: 0;
  padding: 20px;
  overflow: hidden;
  color: #f1f8f8;
  background:
    radial-gradient(
      ellipse 90% 65% at 50% 0%,
      #2d6266 0%,
      #12353d 64%,
      transparent 100%
    ),
    #0c242e;
  border: 1px solid #b597625e;
  border-radius: var(--radius-card);
  isolation: isolate;

  &::before,
  &::after {
    position: absolute;
    z-index: -1;
    width: 142%;
    height: 51%;
    pointer-events: none;
    content: '';
    border-top: 1px solid #e5ca8538;
    border-radius: 50%;
    box-shadow: 0 -10px 34px #e5ca8510;
    mask-image: linear-gradient(90deg, #000 14%, transparent 34% 78%, #000 98%);
  }

  &::before {
    inset: 52% auto auto -20%;
    transform: rotate(-13deg);
  }

  &::after {
    inset: 57% auto auto -24%;
    transform: rotate(-20deg);
  }

  &--centered {
    justify-items: center;
    padding: 20px 22px 22px;
    text-align: center;
  }

  &--wide,
  &--banner {
    grid-template-columns: minmax(0, 1fr) 28%;
    column-gap: 8px;
    align-items: center;
    background:
      radial-gradient(ellipse at 87% 0%, #27565d, transparent 78%), #0e2d38;
  }

  &--wide::before,
  &--wide::after,
  &--banner::before,
  &--banner::after {
    mask-image: linear-gradient(90deg, transparent 53%, #000 84%);
  }

  &--banner {
    grid-template-columns: minmax(0, 1fr) 34%;
    row-gap: 8px;
    padding: 14px 16px;
  }

  &__gift {
    display: block;
    width: min(53vw, 204px);
    height: auto;
    aspect-ratio: 1;
    object-fit: contain;
    filter: drop-shadow(0 12px 14px #05191f94);
  }

  &--wide &__gift,
  &--banner &__gift {
    grid-area: 1 / 2;
    width: 100%;
  }

  &--banner &__gift {
    grid-row: 1 / span 2;
    width: 115%;
    max-width: none;
  }

  &__copy {
    display: grid;
    min-width: 0;
  }

  &__heading {
    display: grid;
    gap: 6px;
    margin: 0;
    font-size: inherit;
  }

  &__label {
    font-size: 0.79rem;
    font-weight: 750;
    line-height: 1.4;
    color: #f8d994;
    text-transform: uppercase;
    letter-spacing: 0.17em;
  }

  &__amount {
    font-size: clamp(2rem, 10vw, 3.5rem);
    font-weight: 800;
    font-variant-numeric: tabular-nums;
    line-height: 1.05;
    color: #ffe0a1;
    letter-spacing: -0.045em;
    overflow-wrap: anywhere;
    background: linear-gradient(180deg, #fff4cc 10%, #e2ac56 81%);
    background-clip: text;
    -webkit-text-fill-color: transparent;
  }

  &--wide &__amount,
  &--banner &__amount {
    font-size: clamp(1.5rem, 7.8vw, 2.5rem);
  }

  &__body {
    display: grid;
    gap: 12px;
    width: 100%;
    min-width: 0;
  }

  &--wide &__body {
    grid-column: 1 / -1;
  }
}
</style>
