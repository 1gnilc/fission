<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

import LedgerRecords from './records.vue';

const { t } = useI18n();
</script>

<template>
  <main class="mobile-page ledger-page">
    <NavBar left-arrow :title="t('ledger.title')" />
    <LedgerRecords />
  </main>
</template>

<style scoped lang="scss">
.ledger-page {
  overflow-x: clip;
}
</style>
