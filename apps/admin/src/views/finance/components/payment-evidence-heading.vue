<script setup lang="ts">
import { IconifyIcon } from '@vben/icons';

import { ElButton } from 'element-plus';

import { $t } from '#/locales';

interface Props {
  accessCode: string;
  loading: boolean;
  title: string;
}

defineProps<Props>();
const emit = defineEmits<{ refresh: [] }>();
</script>

<template>
  <div class="payment-evidence-heading">
    <h4>{{ title }}</h4>
    <ElButton
      v-access:code="accessCode"
      :aria-busy="loading"
      :aria-label="$t('page.finance.common.refresh')"
      :disabled="loading"
      :title="$t('page.finance.common.refresh')"
      circle
      text
      @click="emit('refresh')"
    >
      <IconifyIcon
        aria-hidden="true"
        icon="lucide:refresh-cw"
        class="size-4"
        :class="{ 'animate-spin': loading }"
      />
    </ElButton>
  </div>
</template>

<style scoped>
.payment-evidence-heading {
  display: flex;
  gap: 0.5rem;
  align-items: center;
  justify-content: space-between;
}

.payment-evidence-heading h4 {
  margin: 0;
}
</style>
