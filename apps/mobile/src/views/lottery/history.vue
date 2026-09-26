<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

import LotteryEntries from './entries.vue';

const { t } = useI18n();
</script>

<template>
  <main class="mobile-page lottery-history">
    <NavBar left-arrow :title="t('lottery.history')" />
    <div class="mobile-page__content lottery-history__content">
      <LotteryEntries history />
    </div>
  </main>
</template>

<style scoped lang="scss">
.lottery-history__content {
  padding-top: 16px;
}
</style>
