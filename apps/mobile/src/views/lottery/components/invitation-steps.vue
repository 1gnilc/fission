<script setup lang="ts">
import { useI18n } from 'vue-i18n';
const { t } = useI18n();
const steps = [
  { title: 'lottery.steps.shareTitle', text: 'lottery.steps.shareText' },
  { title: 'lottery.steps.depositTitle', text: 'lottery.steps.depositText' },
  { title: 'lottery.steps.numberTitle', text: 'lottery.steps.numberText' },
];
</script>

<template>
  <ol class="lottery-steps">
    <li
      v-for="(step, index) in steps"
      :key="step.title"
      class="lottery-steps__item"
    >
      <span class="lottery-steps__number" aria-hidden="true">{{
        index + 1
      }}</span>
      <div>
        <strong>{{ t(step.title) }}</strong>
        <p>{{ t(step.text) }}</p>
      </div>
    </li>
  </ol>
</template>

<style scoped lang="scss">
.lottery-steps {
  padding: 0;
  margin: 18px 0 0;
  list-style: none;

  &__item {
    position: relative;
    display: flex;
    gap: 14px;
    align-items: flex-start;
    padding-bottom: 20px;
  }

  &__item:not(:last-child)::after {
    position: absolute;
    top: 30px;
    bottom: 0;
    left: 14px;
    width: 1px;
    content: '';
    background: var(--color-edge);
  }

  &__item:last-child {
    padding-bottom: 0;
  }

  &__number {
    display: grid;
    flex-shrink: 0;
    place-items: center;
    width: 29px;
    height: 29px;
    font-size: 12px;
    color: var(--color-primary);
    border: 1px solid var(--color-edge);
    border-radius: 50%;
  }

  strong {
    font-size: 14px;
  }

  p {
    margin: 4px 0 0;
    font-size: 12px;
    line-height: 1.7;
    color: var(--color-text-2);
  }
}
</style>
