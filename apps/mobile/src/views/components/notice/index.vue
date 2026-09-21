<script setup lang="ts">
import RichTextBody from '#/components/content/rich-text-body.vue';

defineOptions({ name: 'NoticeDialog' });

defineProps<{
  closeText: string;
  confirmText: string;
  content: string;
  modelValue: boolean;
  title: string;
}>();

const emit = defineEmits<{
  acknowledge: [];
  'update:modelValue': [value: boolean];
}>();

function updateOpen(value: boolean) {
  emit('update:modelValue', value);
  if (!value) emit('acknowledge');
}

function close() {
  updateOpen(false);
}
</script>

<template>
  <van-popup
    :show="modelValue"
    class="notice-dialog"
    role="dialog"
    aria-modal="true"
    :aria-label="title"
    :close-on-click-overlay="false"
    @update:show="updateOpen"
  >
    <header class="notice-dialog__header">
      <span class="notice-dialog__mark" aria-hidden="true">
        <van-icon name="volume-o" size="20" />
      </span>
      <h2 class="notice-dialog__title">{{ title }}</h2>
      <button
        class="notice-dialog__close"
        type="button"
        :aria-label="closeText"
        @click="close"
      >
        <van-icon name="cross" aria-hidden="true" />
      </button>
    </header>

    <div class="notice-dialog__body">
      <RichTextBody class="notice-dialog__content" :content="content" />
    </div>

    <footer class="notice-dialog__footer">
      <van-button
        class="notice-dialog__confirm"
        block
        type="default"
        @click="close"
      >
        {{ confirmText }}
      </van-button>
    </footer>
  </van-popup>
</template>

<style scoped lang="scss">
.notice-dialog {
  display: flex;
  flex-direction: column;
  width: 394px;
  max-width: calc(100vw - 36px);
  max-height: min(680px, calc(100vh - 24px));
  max-height: min(680px, calc(100dvh - 24px));
  overflow: hidden;
  background: var(--color-surface-solid);
  border-radius: var(--radius-popup);
  box-shadow: var(--shadow-panel);

  &__header,
  &__footer {
    flex: none;
  }

  &__header {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 44px;
    gap: 12px;
    align-items: center;
    padding: 20px 22px;
  }

  &__mark {
    display: grid;
    flex: none;
    place-items: center;
    justify-self: start;
    width: 32px;
    height: 32px;
    color: var(--color-text-2);
  }

  &__title {
    grid-row: 2;
    grid-column: 1 / -1;
    min-width: 0;
    margin: 0;
    font-size: 22px;
    font-weight: 550;
    line-height: 1.3;
    color: var(--color-text);
    text-align: left;
    overflow-wrap: anywhere;
  }

  &__close {
    display: grid;
    flex: none;
    grid-row: 1;
    grid-column: 2;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    font-size: 20px;
    color: var(--color-text);
    cursor: pointer;
    background: var(--color-recessed);
    border: 0;
    border-radius: var(--radius-round);

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__body {
    flex: 1 1 auto;
    width: 100%;
    min-width: 0;
    min-height: 0;
    padding: 0 22px 24px;
    overflow: hidden auto;
    overscroll-behavior: contain;
    color: var(--color-text);
    -webkit-overflow-scrolling: touch;
  }

  &__content {
    min-width: 0;
    max-width: 100%;
  }

  &__footer {
    padding: 18px 22px 22px;
    border-top: 1px solid var(--color-edge);
  }

  &__confirm {
    height: 46px;
    font-weight: 600;
    color: var(--color-on-primary);
    background: var(--color-primary);
    border: 0;
    border-radius: var(--radius-button);
  }
}
</style>
