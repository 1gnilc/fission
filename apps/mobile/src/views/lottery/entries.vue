<script setup lang="ts">
import type { LotteryEntryFilter } from './presentation';

import type { LotteryApi } from '#/api/core/lottery';

import { onScopeDispose, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getLotteryEntries } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';

import { formatPrizeAmount, lotteryTierMessageKeys } from './presentation';

const props = withDefaults(
  defineProps<{
    filter?: LotteryEntryFilter;
    invitationAvailable?: boolean;
    records?: boolean;
    roundId?: string;
  }>(),
  {
    records: false,
    filter: 'ALL',
    invitationAvailable: true,
    roundId: undefined,
  },
);
const { t, locale } = useI18n();
const entries = ref<LotteryApi.Entry[]>([]);
const loading = ref(false);
const failed = ref(false);
const finished = ref(false);
let currentPage = 1;
let generation = 0;

function entryStatusKey(entry: LotteryApi.Entry) {
  if (entry.progressStatus !== 'SETTLED') return 'lottery.filters.pending';
  return entry.tier === null ? 'lottery.notWon' : 'lottery.won';
}

async function loadNext() {
  if (loading.value || finished.value) return;
  const requestGeneration = generation;
  loading.value = true;
  failed.value = false;
  try {
    const result = await getLotteryEntries({
      currentPage,
      pageSize: 20,
      roundId: props.roundId,
      result: props.filter === 'ALL' ? undefined : props.filter,
    });
    if (requestGeneration !== generation) return;
    entries.value.push(...result.list);
    finished.value = entries.value.length >= result.totalCount;
    currentPage++;
  } catch {
    if (requestGeneration === generation) failed.value = true;
  } finally {
    if (requestGeneration === generation) loading.value = false;
  }
}
watch(
  [() => props.roundId, () => props.records, () => props.filter],
  () => {
    generation++;
    currentPage = 1;
    entries.value = [];
    loading.value = false;
    failed.value = false;
    finished.value = !props.records && !props.roundId;
    void loadNext();
  },
  { immediate: true },
);
onScopeDispose(() => {
  generation++;
});
</script>

<template>
  <div class="lottery-entries">
    <van-loading
      v-if="loading && !entries.length"
      class="lottery-entries__loading"
    >
      {{ t('lottery.loading') }}
    </van-loading>
    <EmptyState
      v-else-if="!entries.length && !failed"
      :description="
        t(
          records
            ? filter === 'ALL'
              ? 'lottery.noHistory'
              : 'lottery.noMatchingEntries'
            : 'lottery.noNumbers',
        )
      "
    >
      <p
        v-if="invitationAvailable || (records && filter !== 'ALL')"
        class="lottery-entries__empty-hint"
      >
        {{
          t(
            records && filter !== 'ALL'
              ? 'lottery.tryAnotherFilter'
              : 'lottery.noNumbersHint',
          )
        }}
      </p>
      <van-button
        v-if="invitationAvailable && (!records || filter === 'ALL')"
        class="lottery-entries__invite"
        block
        type="primary"
        to="/lottery/invite"
      >
        {{ t('lottery.invite') }}
      </van-button>
    </EmptyState>
    <p v-if="entries.length && !records" class="lottery-entries__ready">
      {{ t('lottery.numbersReady') }}
    </p>
    <ul
      v-if="entries.length"
      class="lottery-entries__list"
      :class="{ 'lottery-entries__list--numbers': !records }"
    >
      <li
        v-for="entry in entries"
        :key="`${entry.roundId}:${entry.number}`"
        class="lottery-entries__item"
      >
        <RouterLink
          class="lottery-entries__link"
          :to="{
            name: 'lottery-entry',
            params: { roundId: entry.roundId, number: entry.number },
          }"
        >
          <div v-if="records" class="lottery-entries__heading">
            <strong>{{
              t('lottery.roundCode', { code: entry.roundCode })
            }}</strong>
            <span
              :class="{
                'lottery-entries__won': entry.tier !== null,
                'lottery-entries__pending': entry.progressStatus !== 'SETTLED',
              }"
            >
              {{ t(entryStatusKey(entry)) }}
            </span>
          </div>
          <div class="lottery-entries__number-row">
            <van-icon v-if="records" name="coupon-o" aria-hidden="true" />
            <div>
              <span class="lottery-entries__label">{{
                t('lottery.number')
              }}</span>
              <strong class="lottery-entries__number">{{
                entry.number
              }}</strong>
            </div>
            <van-icon v-if="records" name="arrow" aria-hidden="true" />
            <span v-else class="lottery-entries__ticket-status">{{
              t(entryStatusKey(entry))
            }}</span>
          </div>
          <div v-if="records" class="lottery-entries__meta">
            <time :datetime="entry.drawTime">{{
              formatDateTime(entry.drawTime, entry.timeZone)
            }}</time>
            <span>{{ t('lottery.viewDetails') }}</span>
          </div>
          <div
            v-if="records && entry.tier !== null && entry.amount !== null"
            class="lottery-entries__reward"
          >
            {{
              t('lottery.tier', { tier: t(lotteryTierMessageKeys[entry.tier]) })
            }}
            · {{ formatPrizeAmount(entry.amount, locale) }}
          </div>
        </RouterLink>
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

  &__empty-hint {
    max-width: 300px;
    margin: 0;
    font-size: 13px;
    line-height: 1.7;
    color: var(--color-text-2);
    text-align: center;
  }

  &__invite {
    margin-top: 16px;
  }

  &__list {
    padding: 0;
    margin: 0 0 16px;
    list-style: none;
  }

  &__ready {
    margin: 0 0 14px;
    font-size: 14px;
    color: var(--color-text-2);
  }

  &__item {
    position: relative;
    min-width: 0;
    padding: 18px 0 18px 29px;
    margin-left: 6px;
    border-left: 1px solid var(--color-edge);
  }

  &__item::before {
    position: absolute;
    top: 22px;
    left: -5px;
    width: 9px;
    height: 9px;
    content: '';
    background: var(--color-primary);
    border-radius: 50%;
  }

  &__link {
    display: block;
    color: var(--color-text);
  }

  &__heading,
  &__meta {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 12px;
    align-items: baseline;
    justify-content: space-between;
    font-size: 11px;
  }

  &__heading strong {
    font-weight: 500;
    overflow-wrap: anywhere;
  }

  &__heading span,
  &__meta,
  &__label {
    color: var(--color-text-2);
  }

  &__number-row {
    display: flex;
    gap: 12px;
    align-items: center;
    padding: 14px 0;
  }

  &__number-row > .van-icon:first-child {
    font-size: 22px;
    color: var(--color-primary);
  }

  &__number-row > .van-icon:last-child {
    margin-left: auto;
    color: var(--color-text-2);
  }

  &__number-row > div {
    min-width: 0;
  }

  &__label {
    font-size: 11px;
  }

  &__number {
    display: block;
    font-size: 28px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.35;
    letter-spacing: 0.04em;
    overflow-wrap: anywhere;
  }

  &__meta {
    font-size: 11px;
  }

  &__reward {
    margin-top: 12px;
    font-variant-numeric: tabular-nums;
    color: var(--color-warning);
    overflow-wrap: anywhere;
  }

  &__heading &__won {
    color: var(--color-warning);
  }

  &__heading &__pending {
    color: var(--color-primary);
  }

  &__list--numbers {
    display: grid;
    gap: 10px;
  }

  &__list--numbers &__item {
    padding: 0;
    margin-left: 0;
    background: var(--color-recessed);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-field);
  }

  &__list--numbers &__item::before {
    display: none;
  }

  &__list--numbers &__number-row {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 68px;
    gap: 0;
    align-items: stretch;
    padding: 0;
  }

  &__list--numbers &__number-row > div {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    align-items: center;
    padding: 12px;
  }

  &__list--numbers &__number {
    font-size: 21px;
  }

  &__ticket-status {
    display: grid;
    place-items: center;
    font-size: 11px;
    color: var(--color-text-2);
    border-left: 1px dashed var(--color-edge);
  }
}
</style>
