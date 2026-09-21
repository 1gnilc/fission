<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import EmptyState from '#/components/empty-state/index.vue';

const { t } = useI18n();
</script>

<template>
  <main class="mobile-page mobile-page--empty">
    <EmptyState icon="warning-o" :description="t('notFound.title')">
      <van-button round to="/" type="primary">
        {{ t('notFound.back') }}
      </van-button>
    </EmptyState>
  </main>
</template>
