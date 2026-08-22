<script setup lang="ts">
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
      <!-- eslint-disable-next-line vue/no-v-html -->
      <div class="notice-dialog__content" v-html="content"></div>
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
  width: 360px;
  max-width: calc(100vw - 24px);
  min-height: min(360px, calc(100vh - 32px));
  min-height: min(360px, calc(100dvh - 32px));
  max-height: min(680px, calc(100vh - 24px));
  max-height: min(680px, calc(100dvh - 24px));
  overflow: hidden;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 12px;
  box-shadow: 0 20px 48px rgb(0 0 0 / 35%);

  &__header,
  &__footer {
    flex: none;
  }

  &__header {
    display: flex;
    gap: 10px;
    align-items: center;
    padding: 16px 18px;
    background: var(--color-nav);
    border-bottom: 1px solid var(--color-border);
  }

  &__mark {
    display: grid;
    flex: none;
    place-items: center;
    width: 34px;
    height: 34px;
    color: var(--color-on-primary);
    background: var(--color-primary);
    border-radius: 8px;
  }

  &__title {
    flex: 1;
    min-width: 0;
    margin: 0;
    font-size: 18px;
    font-weight: 600;
    line-height: 1.4;
    color: var(--color-text);
    text-align: left;
    overflow-wrap: anywhere;
  }

  &__close {
    display: grid;
    flex: none;
    place-items: center;
    width: 34px;
    height: 34px;
    padding: 0;
    font-size: 20px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 6px;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__body {
    flex: 1 1 auto;
    width: calc(100% - 32px);
    min-width: 0;
    min-height: 0;
    padding: 18px;
    margin: 16px;
    overflow: hidden auto;
    overscroll-behavior: contain;
    color: #263238;
    background: #f8fafc;
    border: 1px solid #e3eaf0;
    border-radius: 8px;
    -webkit-overflow-scrolling: touch;
  }

  &__content {
    min-width: 0;
    max-width: 100%;
    font-size: 14px;
    line-height: 1.6;
    overflow-wrap: anywhere;

    :deep(p),
    :deep(ul),
    :deep(ol) {
      margin: 0 0 12px;
    }

    :deep(p),
    :deep(span) {
      white-space: normal !important;
    }

    :deep(p:last-child),
    :deep(ul:last-child),
    :deep(ol:last-child) {
      margin-bottom: 0;
    }

    :deep(ul),
    :deep(ol) {
      padding-left: 20px;
    }

    :deep(a) {
      font-weight: 600;
      color: #1677a6;
      text-decoration: underline;
    }

    :deep(img),
    :deep(video) {
      max-width: 100%;
      height: auto;
    }

    :deep(table) {
      width: 100%;
      border-collapse: collapse;
    }
  }

  &__footer {
    padding: 0 16px 16px;
  }

  &__confirm {
    height: 42px;
    font-weight: 600;
    color: var(--color-on-primary);
    background: var(--color-primary);
    border: 0;
    border-radius: 8px;
  }
}
</style>
