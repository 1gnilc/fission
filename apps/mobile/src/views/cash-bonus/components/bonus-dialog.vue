<script setup lang="ts">
import { useTemplateRef, watchEffect } from 'vue';

defineProps<{
  label: string;
  sheet?: boolean;
}>();
const shown = defineModel<boolean>({ required: true });
const dialog = useTemplateRef('dialog');

watchEffect(
  () => {
    const element = dialog.value;
    if (!element) return;
    if (shown.value && !element.open) element.showModal();
    if (!shown.value && element.open) element.close();
  },
  { flush: 'post' },
);
</script>

<template>
  <dialog
    ref="dialog"
    class="cash-bonus-dialog"
    :class="{ 'cash-bonus-dialog--sheet': sheet }"
    :aria-label="label"
    @cancel.prevent="shown = false"
  >
    <slot></slot>
  </dialog>
</template>

<style scoped lang="scss">
.cash-bonus-dialog {
  inset: 0;
  width: min(392px, calc(100% - 32px));
  max-width: none;
  max-height: calc(100dvh - 24px);
  padding: 0;
  margin: auto;
  color: var(--color-text);
  background: transparent;
  border: 0;
  border-radius: var(--radius-card);

  &::backdrop {
    background-color: var(--color-overlay);
    backdrop-filter: blur(3px);
  }

  &--sheet {
    width: min(100%, var(--mobile-page-width));
    max-height: calc(100dvh - 12px);
    margin: auto auto 0;
    border-radius: var(--radius-popup) var(--radius-popup) 0 0;
  }
}

:global(:root:has(.cash-bonus-dialog[open])) {
  overflow: hidden;
}
</style>
