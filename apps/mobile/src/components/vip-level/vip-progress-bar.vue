<script setup lang="ts">
import { useI18n } from 'vue-i18n';

defineProps<{
  compact?: boolean;
  percentage: number;
}>();

const { t } = useI18n();
</script>

<template>
  <van-progress
    role="progressbar"
    :aria-label="t('vipLevel.progress')"
    aria-valuemin="0"
    aria-valuemax="100"
    :aria-valuenow="percentage"
    color="linear-gradient(90deg, #d9ab63, var(--vip-gold))"
    track-color="#e4fafa30"
    :percentage="percentage"
    :show-pivot="false"
    :stroke-width="compact ? 4 : 6"
  />
</template>
