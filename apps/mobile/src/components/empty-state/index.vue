<script setup lang="ts">
defineOptions({ inheritAttrs: false });

withDefaults(defineProps<{ icon?: string }>(), { icon: 'notes-o' });
</script>

<template>
  <van-empty v-bind="$attrs" class="empty-state">
    <template #image>
      <slot name="image">
        <van-icon class="empty-state__icon" :name="icon" aria-hidden="true" />
      </slot>
    </template>
    <slot></slot>
  </van-empty>
</template>

<style scoped lang="scss">
.empty-state {
  padding: 36px var(--page-inset);

  :deep(.van-empty__image) {
    display: grid;
    place-items: center;
    width: 64px;
    height: 64px;
    color: var(--color-text-2);
    background: var(--color-recessed);
    border-radius: var(--radius-card);
  }

  &__icon {
    font-size: 32px;
  }

  :deep(.van-empty__description) {
    padding: 0;
    margin-top: 16px;
    font-size: 14px;
    line-height: 1.6;
    color: var(--color-text-2);
  }

  :deep(.van-empty__bottom) {
    margin-top: 20px;
  }
}
</style>
