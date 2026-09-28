<script setup lang="ts">
import type { LotteryEntryFilter } from './presentation';

import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { getLotteryActivity } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';

import LotteryActionBar from './components/action-bar.vue';
import LotteryEntries from './entries.vue';
import { lotteryEntryFilters } from './presentation';

import './lottery.css';

const { t } = useI18n();
const filter = ref<LotteryEntryFilter>('ALL');
const invitationAvailable = ref(false);
const loading = ref(true);
const failed = ref(false);
async function load() {
  loading.value = true;
  failed.value = false;
  try {
    invitationAvailable.value = Boolean(await getLotteryActivity());
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
onMounted(load);
</script>

<template>
  <main class="mobile-page lottery-screen lottery-history">
    <NavBar
      left-arrow
      left-arrow-fallback="/lottery"
      :title="t('lottery.history')"
    />
    <div class="mobile-page__content">
      <header class="lottery-screen__intro">
        <h1>{{ t('lottery.historyTitle') }}</h1>
        <p>{{ t('lottery.historyHint') }}</p>
      </header>
      <van-skeleton v-if="loading" title :row="5" />
      <EmptyState v-else-if="failed" :description="t('lottery.loadFailed')">
        <van-button plain @click="load">{{ t('lottery.retry') }}</van-button>
      </EmptyState>
      <template v-else>
        <van-tabs v-model:active="filter" class="lottery-history__filters">
          <van-tab
            v-for="item in lotteryEntryFilters"
            :key="item.value"
            :name="item.value"
            :title="t(item.label)"
          />
        </van-tabs>
        <LotteryEntries
          records
          :filter="filter"
          :invitation-available="invitationAvailable"
        />
      </template>
    </div>
    <LotteryActionBar v-if="!loading && !failed && invitationAvailable" />
  </main>
</template>

<style scoped>
.lottery-history .lottery-screen__intro h1 {
  white-space: pre-line;
}

.lottery-history__filters {
  --van-tabs-nav-background: transparent;
  --van-tab-active-text-color: var(--color-primary);
  --van-tab-font-size: 13px;
  --van-tabs-bottom-bar-width: calc(25% - 5px);
  --van-tabs-bottom-bar-height: 2px;

  margin: 24px 0 14px;
  border-bottom: 1px solid var(--color-edge);
}
</style>
