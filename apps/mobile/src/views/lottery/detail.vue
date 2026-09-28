<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { computed, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getLotteryActivity, getLotteryEntries } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';

import LotteryActionBar from './components/action-bar.vue';
import InvitationGuide from './components/invitation-guide.vue';
import { formatPrizeAmount, lotteryTierMessageKeys } from './presentation';

import './lottery.css';

const props = defineProps<{ number: string; roundId: string }>();
const { t, locale } = useI18n();
const entry = ref<LotteryApi.Entry | null>(null);
const invitationAvailable = ref(false);
const loading = ref(false);
const failed = ref(false);
const pending = computed(() => entry.value?.progressStatus !== 'SETTLED');
const won = computed(
  () => entry.value?.progressStatus === 'SETTLED' && entry.value.tier !== null,
);
let generation = 0;
async function load() {
  const requestGeneration = ++generation;
  loading.value = true;
  failed.value = false;
  entry.value = null;
  try {
    const [result, activity] = await Promise.all([
      getLotteryEntries({
        currentPage: 1,
        pageSize: 1,
        roundId: props.roundId,
        number: props.number,
      }),
      getLotteryActivity(),
    ]);
    if (requestGeneration === generation) {
      entry.value = result.list[0] ?? null;
      invitationAvailable.value = Boolean(activity);
    }
  } catch {
    if (requestGeneration === generation) failed.value = true;
  } finally {
    if (requestGeneration === generation) loading.value = false;
  }
}
watch(() => [props.roundId, props.number], load, { immediate: true });
</script>

<template>
  <main class="mobile-page lottery-screen lottery-detail">
    <NavBar
      left-arrow
      left-arrow-fallback="/lottery/history"
      :title="t('lottery.resultTitle')"
    />
    <div class="mobile-page__content">
      <van-skeleton v-if="loading" title :row="7" />
      <EmptyState v-else-if="failed" :description="t('lottery.loadFailed')">
        <van-button plain @click="load">
          {{ t('lottery.retry') }}
        </van-button>
      </EmptyState>
      <template v-else-if="entry">
        <header class="lottery-detail__heading">
          <div
            class="lottery-detail__seal"
            :class="{ 'lottery-detail__seal--won': won }"
          >
            <van-icon
              :name="pending ? 'clock-o' : won ? 'gift-o' : 'coupon-o'"
              aria-hidden="true"
            />
          </div>
          <h1>
            {{
              t(
                pending
                  ? 'lottery.result.pendingTitle'
                  : won
                    ? 'lottery.result.wonTitle'
                    : 'lottery.result.notWonTitle',
              )
            }}
          </h1>
          <p>
            {{
              t(
                pending
                  ? 'lottery.result.pendingHint'
                  : won
                    ? 'lottery.result.wonHint'
                    : 'lottery.result.notWonHint',
              )
            }}
          </p>
        </header>
        <section class="lottery-detail__receipt">
          <div class="lottery-detail__round">
            <span>{{ t('lottery.roundCode', { code: entry.roundCode }) }}</span>
            <span>{{
              t(pending ? 'lottery.filters.pending' : 'lottery.drawn')
            }}</span>
          </div>
          <div class="lottery-detail__number">
            <span>{{ t('lottery.number') }}</span>
            <strong>{{ entry.number }}</strong>
          </div>
          <dl>
            <div>
              <dt>{{ t('lottery.earned') }}</dt>
              <dd>{{ t('lottery.earnedHint') }}</dd>
            </div>
            <div>
              <dt>{{ t('lottery.draws') }}</dt>
              <dd>{{ formatDateTime(entry.drawTime, entry.timeZone) }}</dd>
            </div>
            <div>
              <dt>{{ t('lottery.resultTitle') }}</dt>
              <dd>
                {{
                  entry.tier !== null
                    ? t('lottery.tier', {
                        tier: t(lotteryTierMessageKeys[entry.tier]),
                      })
                    : t(pending ? 'lottery.filters.pending' : 'lottery.notWon')
                }}
              </dd>
            </div>
            <template v-if="won && entry.amount !== null">
              <div>
                <dt>{{ t('lottery.prize') }}</dt>
                <dd class="lottery-detail__amount">
                  {{ formatPrizeAmount(entry.amount, locale) }}
                </dd>
              </div>
              <div>
                <dt>{{ t('lottery.payment') }}</dt>
                <dd class="lottery-detail__paid">{{ t('lottery.paid') }}</dd>
              </div>
            </template>
          </dl>
        </section>
        <InvitationGuide
          :text="t(won ? 'lottery.moreNumbersHint' : 'lottery.rule')"
        />
        <RouterLink class="lottery-detail__back" to="/lottery/history">
          {{ t('lottery.backToEntries')
          }}<van-icon name="arrow-left" aria-hidden="true" />
        </RouterLink>
      </template>
      <EmptyState v-else :description="t('lottery.entryNotFound')">
        <van-button plain to="/lottery/history">
          {{ t('lottery.history') }}
        </van-button>
      </EmptyState>
    </div>
    <LotteryActionBar
      v-if="!loading && !failed"
      :history="!entry || !invitationAvailable"
    />
  </main>
</template>

<style scoped lang="scss">
.lottery-detail {
  &__heading {
    padding-top: 8px;
    text-align: center;
  }

  &__heading h1 {
    max-width: 300px;
    margin: 18px auto 12px;
    font-size: 26px;
    font-weight: 600;
    line-height: 1.3;
    letter-spacing: -0.03em;
    text-wrap: balance;
  }

  &__heading p {
    margin: 0;
    font-size: 13px;
    line-height: 1.8;
    color: var(--color-text-2);
  }

  &__seal {
    display: grid;
    place-items: center;
    width: 80px;
    height: 80px;
    margin: 0 auto;
    font-size: 35px;
    color: var(--color-primary);
    background: var(--color-recessed);
    border: 1px solid var(--color-edge);
    border-radius: 50%;
  }

  &__seal--won {
    color: var(--color-warning);
  }

  &__receipt {
    padding: 20px;
    margin-top: 24px;
    background: var(--color-surface);
    border-radius: var(--radius-card);
  }

  &__round {
    display: flex;
    gap: 12px;
    align-items: baseline;
    justify-content: space-between;
    padding-bottom: 14px;
    font-size: 12px;
    color: var(--color-text-2);
    overflow-wrap: anywhere;
    border-bottom: 1px dashed var(--color-edge);
  }

  &__number {
    padding: 20px 0;
    text-align: center;
  }

  &__number span {
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__number strong {
    display: block;
    font-size: clamp(25px, 9vw, 40px);
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.4;
    letter-spacing: 0.06em;
    overflow-wrap: anywhere;
  }

  dl {
    margin: 0;
  }

  dl > div {
    display: grid;
    grid-template-columns: 70px minmax(0, 1fr);
    gap: 10px;
    padding: 12px 0;
    font-size: 12px;
    border-top: 1px solid var(--color-edge);
  }

  dt {
    color: var(--color-text-2);
  }

  dd {
    margin: 0;
    text-align: right;
    overflow-wrap: anywhere;
  }

  &__back {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: center;
    min-height: 50px;
    padding: 12px 16px;
    margin-top: 16px;
    font-size: 15px;
    font-weight: 600;
    color: var(--color-text);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-button);
  }

  &__paid {
    color: var(--color-success);
  }

  &__amount {
    font-variant-numeric: tabular-nums;
    color: var(--color-warning);
  }
}
</style>
