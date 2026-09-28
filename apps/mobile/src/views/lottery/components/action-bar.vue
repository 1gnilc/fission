<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import CopyIcon from './copy-icon.vue';

withDefaults(
  defineProps<{ copy?: boolean; disabled?: boolean; history?: boolean }>(),
  { copy: false, disabled: false, history: false },
);
defineEmits<{ copy: [] }>();
const { t } = useI18n();
</script>

<template>
  <footer class="lottery-action-bar">
    <p v-if="!history">{{ t('lottery.inviteConditionShort') }}</p>
    <van-button
      v-if="copy"
      block
      type="primary"
      :disabled="disabled"
      @click="$emit('copy')"
    >
      <span>{{ t('lottery.copyLink') }}</span>
      <CopyIcon />
    </van-button>
    <van-button
      v-else
      block
      type="primary"
      :to="history ? '/lottery/history' : '/lottery/invite'"
    >
      <span>{{ t(history ? 'lottery.viewMyEntries' : 'lottery.invite') }}</span>
      <van-icon :name="history ? 'orders-o' : 'arrow'" aria-hidden="true" />
    </van-button>
  </footer>
</template>

<style scoped lang="scss">
.lottery-action-bar {
  position: fixed;
  bottom: 0;
  left: 50%;
  z-index: 90;
  width: 100%;
  max-width: var(--mobile-page-width);
  padding: 10px var(--page-inset) calc(14px + env(safe-area-inset-bottom));
  background: var(--color-nav);
  border-top: 1px solid var(--color-edge);
  transform: translateX(-50%);

  p {
    margin: 0 0 7px;
    font-size: 11px;
    line-height: 1.5;
    color: var(--color-text-2);
    text-align: center;
  }

  .van-button {
    min-height: 48px;
    border-radius: var(--radius-button);
  }

  :deep(.van-button__text) {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: center;
  }

  :deep(.van-button__text > svg),
  :deep(.van-button__text > .van-icon) {
    font-size: 20px;
  }
}
</style>
