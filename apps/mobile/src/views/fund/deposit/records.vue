<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';
import FinanceRecords from '#/views/fund/ledger/records.vue';

const { t } = useI18n();
</script>

<template>
  <main class="mobile-page deposit-records-page">
    <NavBar left-arrow :title="t('deposit.records')" />
    <FinanceRecords kind="deposit" />
  </main>
</template>

<style scoped lang="scss">
.deposit-records-page {
  overflow-x: clip;
}
</style>
