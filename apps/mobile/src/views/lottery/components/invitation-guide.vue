<script setup lang="ts">
import guideImage from '#/assets/images/invite/hero-background.webp';
defineProps<{ text: string }>();
</script>

<template>
  <div class="lottery-guide">
    <img :src="guideImage" alt="" />
    <p>{{ text }}</p>
    <svg
      width="17"
      height="22"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="1.65"
      stroke-linecap="round"
      aria-hidden="true"
    >
      <path d="M3 8a14 14 0 0 1 18 0M6 12a9 9 0 0 1 12 0M9 16a4 4 0 0 1 6 0" />
      <circle cx="12" cy="20" r=".8" />
    </svg>
  </div>
</template>

<style scoped lang="scss">
.lottery-guide {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 14px;
  margin: 24px 0;
  background: var(--color-recessed);
  border-radius: var(--radius-card);

  img {
    flex-shrink: 0;
    width: 44px;
    height: 44px;
    object-fit: cover;
    object-position: 79% 29%;
    border-radius: 50%;
  }

  p {
    flex: 1;
    margin: 0;
    font-size: 12px;
    line-height: 1.65;
    color: var(--color-text-2);
  }

  svg {
    flex-shrink: 0;
    color: var(--color-primary);
  }
}
</style>
