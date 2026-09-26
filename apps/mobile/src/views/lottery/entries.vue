<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getLotteryEntries } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';

import { lotteryProgressMessageKeys } from './message-keys';

const props = defineProps<{ history?: boolean; roundId?: string }>();
const { t, locale } = useI18n();
const auth = useAuthStore();
const entries = ref<LotteryApi.Entry[]>([]);
const loading = ref(false);
const failed = ref(false);
const finished = ref(false);
let currentPage = 1;
let generation = 0;

async function loadNext() {
  if (loading.value || finished.value || !auth.authenticated) return;
  const currentGeneration = generation;
  loading.value = true;
  failed.value = false;
  try {
    const result = await getLotteryEntries({
      currentPage,
      pageSize: 20,
      roundId: props.roundId,
      history: props.history,
    });
    if (currentGeneration !== generation) return;
    entries.value.push(...result.list);
    finished.value = entries.value.length >= result.totalCount;
    currentPage++;
  } catch {
    if (currentGeneration === generation) failed.value = true;
  } finally {
    if (currentGeneration === generation) loading.value = false;
  }
}

watch(
  [() => props.roundId, () => props.history, () => auth.authenticated],
  () => {
    generation++;
    entries.value = [];
    currentPage = 1;
    loading.value = false;
    failed.value = false;
    finished.value = !props.history && !props.roundId;
    void loadNext();
  },
  { immediate: true },
);
</script>

<template>
  <div class="lottery-entries">
    <van-loading
      v-if="loading && entries.length === 0"
      class="lottery-entries__loading"
    >
      {{ t('lottery.loading') }}
    </van-loading>
    <EmptyState
      v-else-if="entries.length === 0 && !failed"
      :description="t(history ? 'lottery.noHistory' : 'lottery.noNumbers')"
    />
    <ul
      v-if="entries.length"
      class="lottery-entries__list"
      :class="{ 'lottery-entries__list--numbers': !history }"
    >
      <li
        v-for="entry in entries"
        :key="entry.number"
        class="lottery-entries__item"
      >
        <template v-if="history">
          <div class="lottery-entries__heading">
            <strong>{{ entry.roundName }}</strong>
            <span
              v-if="entry.progressStatus === 'SETTLED'"
              :class="{ 'lottery-entries__won': entry.tier !== null }"
            >
              {{ t(entry.tier === null ? 'lottery.notWon' : 'lottery.won') }}
            </span>
            <span v-else>{{
              t(lotteryProgressMessageKeys[entry.progressStatus])
            }}</span>
          </div>
          <time class="lottery-entries__time" :datetime="entry.drawTime">{{
            formatDateTime(entry.drawTime)
          }}</time>
        </template>
        <span
          class="lottery-entries__number"
          :aria-label="`${t('lottery.number')} ${entry.number}`"
          v-text="entry.number"
        >
        </span>
        <div
          v-if="history && entry.tier !== null && entry.amount !== null"
          class="lottery-entries__reward"
        >
          <span>{{ t('lottery.tier', { tier: entry.tier }) }}</span>
          <strong>{{ formatNairaString(entry.amount, locale) }}</strong>
        </div>
      </li>
    </ul>
    <van-button v-if="failed" block plain @click="loadNext">
      {{ t('lottery.retry') }}
    </van-button>
    <van-button
      v-else-if="!finished && entries.length"
      block
      plain
      :loading="loading"
      @click="loadNext"
    >
      {{ t('lottery.loadMore') }}
    </van-button>
  </div>
</template>

<style scoped lang="scss">
.lottery-entries {
  &__loading {
    padding: 24px 0;
    text-align: center;
  }

  &__list {
    display: grid;
    padding: 0;
    margin: 0 0 16px;
    list-style: none;
  }

  &__list--numbers {
    grid-template-columns: repeat(auto-fit, minmax(110px, 1fr));
    gap: 10px;
  }

  &__item {
    min-width: 0;
    padding: 16px 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &__list--numbers &__item {
    padding: 12px;
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-field);
  }

  &__heading,
  &__reward {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 16px;
    align-items: baseline;
    justify-content: space-between;
  }

  &__heading strong {
    overflow-wrap: anywhere;
  }

  &__heading span,
  &__time {
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__time {
    display: block;
    margin-top: 4px;
  }

  &__number {
    display: block;
    margin-top: 8px;
    font-size: 18px;
    font-variant-numeric: tabular-nums;
    overflow-wrap: anywhere;
  }

  &__list--numbers &__number {
    margin: 0;
  }

  &__reward {
    margin-top: 12px;
  }

  &__won,
  &__reward strong {
    color: var(--color-success);
  }
}
</style>
