<script setup lang="ts">
import { IconifyIcon } from '@vben/icons';

import { ElButton } from 'element-plus';

import { $t } from '#/locales';

/** 支付诊断证据区域的权限和加载状态。 */
interface Props {
  /** 控制诊断区域操作入口展示的前端访问码。 */
  accessCode: string;
  /** 诊断数据是否正在加载。 */
  loading: boolean;
  /** 已本地化的证据区域标题。 */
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
      :aria-label="$t('finance.common.refresh')"
      :disabled="loading"
      :title="$t('finance.common.refresh')"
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
