<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getLotteryActivity } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';

import LotteryActionBar from './components/action-bar.vue';
import PrizeList from './components/prize-list.vue';
import PrizeSheet from './components/prize-sheet.vue';
import PrizeWheel from './components/prize-wheel.vue';

import './lottery.css';

const { t } = useI18n();
const activity = ref<LotteryApi.Activity | null>(null);
const loading = ref(false);
const failed = ref(false);
const selectedPrize = ref<LotteryApi.Prize>();
const prizeVisible = ref(false);
function selectPrize(prize: LotteryApi.Prize) {
  selectedPrize.value = prize;
  prizeVisible.value = true;
}
async function refresh() {
  if (loading.value) return;
  loading.value = true;
  failed.value = false;
  try {
    activity.value = await getLotteryActivity();
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
onMounted(refresh);
const rules = [
  {
    question: 'lottery.rules.qualificationTitle',
    answer: 'lottery.rules.qualification',
  },
  { question: 'lottery.rules.moreTitle', answer: 'lottery.rules.more' },
  { question: 'lottery.rules.drawTitle', answer: 'lottery.rules.draw' },
  { question: 'lottery.rules.prizeTitle', answer: 'lottery.rules.prize' },
  { question: 'lottery.rules.pauseTitle', answer: 'lottery.rules.pause' },
  { question: 'lottery.rules.historyTitle', answer: 'lottery.rules.history' },
];
</script>

<template>
  <main class="mobile-page lottery-screen lottery-rewards">
    <NavBar
      left-arrow
      left-arrow-fallback="/lottery"
      :title="t('lottery.prizesAndRules')"
    />
    <div class="mobile-page__content">
      <header class="lottery-screen__intro">
        <h1>{{ t('lottery.prizes') }}</h1>
        <p>{{ t('lottery.prizeHint') }}</p>
      </header>
      <van-skeleton v-if="loading" title :row="6" />
      <EmptyState v-else-if="failed" :description="t('lottery.loadFailed')">
        <van-button plain @click="refresh">
          {{ t('lottery.retry') }}
        </van-button>
      </EmptyState>
      <template v-else-if="activity">
        <PrizeWheel :prizes="activity.prizes" @select="selectPrize" />
        <h2 class="lottery-rewards__round">
          {{ t('lottery.roundCode', { code: activity.code }) }}
        </h2>
        <PrizeList catalog :prizes="activity.prizes" />
        <dl class="lottery-rewards__schedule">
          <div>
            <dt>{{ t('lottery.starts') }}</dt>
            <dd>{{ formatDateTime(activity.startTime, activity.timeZone) }}</dd>
          </div>
          <div>
            <dt>{{ t('lottery.draws') }}</dt>
            <dd>{{ formatDateTime(activity.drawTime, activity.timeZone) }}</dd>
          </div>
        </dl>
      </template>
      <EmptyState v-else :description="t('lottery.noActivity')" />
      <section class="lottery-screen__section">
        <div class="lottery-screen__heading">
          <h2>{{ t('lottery.rulesTitle') }}</h2>
        </div>
        <details
          v-for="(rule, index) in rules"
          :key="rule.question"
          class="lottery-rewards__rule"
          :open="index === 0"
        >
          <summary>{{ t(rule.question) }}</summary>
          <p>{{ t(rule.answer) }}</p>
        </details>
      </section>
    </div>
    <LotteryActionBar v-if="!loading && !failed" :history="!activity" />
    <PrizeSheet v-model:show="prizeVisible" :prize="selectedPrize" />
  </main>
</template>

<style scoped lang="scss">
.lottery-rewards {
  &__round {
    font-size: 18px;
    font-weight: 550;
    overflow-wrap: anywhere;
  }

  &__schedule {
    padding: 16px 0;
    margin: 12px 0 0;
  }

  &__schedule > div {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    justify-content: space-between;
    padding: 8px 0;
    font-size: 13px;
  }

  &__schedule dt {
    color: var(--color-text-2);
  }

  &__schedule dd {
    margin: 0;
    font-variant-numeric: tabular-nums;
  }

  &__rule {
    padding: 14px 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &__rule summary {
    min-height: 32px;
    font-size: 14px;
    font-weight: 550;
    line-height: 1.7;
    cursor: pointer;
  }

  &__rule p {
    margin: 12px 0 4px;
    font-size: 13px;
    line-height: 1.8;
    color: var(--color-text-2);
  }
}
</style>
