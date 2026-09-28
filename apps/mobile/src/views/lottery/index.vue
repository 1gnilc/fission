<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDate, formatDateTime } from '@vben/utils';

import {
  getLotteryActivity,
  getLotteryEntries,
  getLotteryPublished,
} from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';

import LotteryActionBar from './components/action-bar.vue';
import InvitationGuide from './components/invitation-guide.vue';
import InvitationSteps from './components/invitation-steps.vue';
import PrizeList from './components/prize-list.vue';
import PrizeSheet from './components/prize-sheet.vue';
import PrizeWheel from './components/prize-wheel.vue';
import LotteryEntries from './entries.vue';
import { lotteryProgressMessageKeys } from './message-keys';
import { formatPrizeAmount, lotteryTierMessageKeys } from './presentation';

import './lottery.css';

const { t, locale } = useI18n();
const activity = ref<LotteryApi.Activity | null>(null);
const published = ref<LotteryApi.Published | null>(null);
const ownResult = ref<LotteryApi.Entry>();
const loading = ref(false);
const failed = ref(false);
const selectedPrize = ref<LotteryApi.Prize>();
const prizeVisible = ref(false);
const allWinners = ref(false);
const prizes = computed(
  () => activity.value?.prizes.toSorted((a, b) => a.tier - b.tier) ?? [],
);
const firstPrize = computed(() => prizes.value[0]);
const winners = computed(() =>
  allWinners.value
    ? published.value?.winners
    : published.value?.winners.slice(0, 3),
);

function selectPrize(prize: LotteryApi.Prize) {
  selectedPrize.value = prize;
  prizeVisible.value = true;
}
async function load() {
  if (loading.value) return;
  loading.value = true;
  failed.value = false;
  prizeVisible.value = false;
  try {
    const [current, results] = await Promise.all([
      getLotteryActivity(),
      getLotteryPublished(),
    ]);
    let resultEntry: LotteryApi.Entry | undefined;
    if (current && results) {
      const query = { roundId: results.id, currentPage: 1, pageSize: 1 };
      const [wins, entries] = await Promise.all([
        getLotteryEntries({ ...query, result: 'WON' }),
        getLotteryEntries(query),
      ]);
      resultEntry = wins.list[0] ?? entries.list[0];
    }
    activity.value = current;
    published.value = results;
    ownResult.value = resultEntry;
    allWinners.value = false;
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
onMounted(load);
</script>

<template>
  <main class="mobile-page lottery-screen lottery-page">
    <NavBar left-arrow left-arrow-fallback="/" :title="t('lottery.title')">
      <template #right>
        <RouterLink class="lottery-screen__nav-link" to="/lottery/rewards">
          {{ t('lottery.prizesAndRules') }}
        </RouterLink>
      </template>
    </NavBar>
    <div class="mobile-page__content">
      <van-skeleton v-if="loading && !activity" title :row="8" />
      <EmptyState v-else-if="failed" :description="t('lottery.loadFailed')">
        <van-button plain @click="load">{{ t('lottery.retry') }}</van-button>
      </EmptyState>
      <template v-else>
        <section v-if="activity" class="lottery-page__hero">
          <div class="lottery-page__round">
            <span>{{ t('lottery.roundCode', { code: activity.code }) }}</span>
            <span>{{
              t(lotteryProgressMessageKeys[activity.progressStatus])
            }}</span>
          </div>
          <h1>{{ t('lottery.heroTitle') }}</h1>
          <p v-if="firstPrize" class="lottery-page__featured">
            {{
              t(
                'lottery.prizeSummary',
                {
                  tier: t(lotteryTierMessageKeys[firstPrize.tier]),
                  count: firstPrize.slotCount,
                  amount: formatPrizeAmount(firstPrize.amount, locale),
                },
                firstPrize.slotCount,
              )
            }}
          </p>
          <PrizeWheel :prizes="prizes" @select="selectPrize" />
          <p class="lottery-page__caption">{{ t('lottery.explorePrizes') }}</p>
          <p class="lottery-page__condition">{{ t('lottery.rule') }}</p>
          <van-button
            class="lottery-page__invite"
            block
            type="primary"
            to="/lottery/invite"
          >
            {{ t('lottery.invite')
            }}<van-icon name="arrow" aria-hidden="true" />
          </van-button>
          <dl class="lottery-page__facts">
            <div class="lottery-page__draw-fact">
              <van-icon name="clock-o" aria-hidden="true" />
              <dt>{{ t('lottery.draws') }}</dt>
              <dd>
                <time
                  :datetime="activity.drawTime"
                  :title="formatDateTime(activity.drawTime, activity.timeZone)"
                  v-text="
                    formatDate(
                      activity.drawTime,
                      'D MMM · HH:mm',
                      activity.timeZone,
                    )
                  "
                ></time>
                <small>{{
                  formatDate(activity.drawTime, '[GMT]Z', activity.timeZone)
                }}</small>
              </dd>
            </div>
            <div>
              <dt>{{ t('lottery.entries') }}</dt>
              <dd>
                {{
                  new Intl.NumberFormat(locale).format(
                    BigInt(activity.entryCount),
                  )
                }}
              </dd>
            </div>
          </dl>
          <p
            v-if="activity.progressStatus === 'NOT_STARTED'"
            class="lottery-screen__notice"
          >
            {{
              t('lottery.upcomingHint', {
                time: formatDateTime(activity.startTime, activity.timeZone),
              })
            }}
          </p>
        </section>
        <section v-else class="lottery-page__inactive">
          <van-icon name="clock-o" aria-hidden="true" />
          <h1>{{ t('lottery.noActivity') }}</h1>
          <p>{{ t('lottery.noActivityHint') }}</p>
          <van-button block type="primary" to="/lottery/history">
            {{ t('lottery.viewMyEntries') }}
          </van-button>
        </section>
        <RouterLink
          v-if="activity && ownResult"
          class="lottery-page__result-link"
          :to="{
            name: 'lottery-entry',
            params: { roundId: ownResult.roundId, number: ownResult.number },
          }"
        >
          <van-icon
            :name="ownResult.tier !== null ? 'gift-o' : 'coupon-o'"
            aria-hidden="true"
          />
          <span>
            {{ t('lottery.resultsReady', { code: ownResult.roundCode }) }}
            <strong>{{
              t(
                ownResult.tier !== null
                  ? 'lottery.resultWon'
                  : 'lottery.resultReady',
              )
            }}</strong>
          </span>
          <van-icon name="arrow" aria-hidden="true" />
        </RouterLink>
        <section
          v-if="activity"
          class="lottery-screen__section"
          :aria-label="t('lottery.prizes')"
        >
          <div class="lottery-screen__heading">
            <h2>{{ t('lottery.prizes') }}</h2>
          </div>
          <PrizeList :prizes="prizes.slice(0, 3)" />
          <RouterLink class="lottery-screen__link" to="/lottery/rewards">
            {{ t('lottery.allPrizes')
            }}<van-icon name="arrow" aria-hidden="true" />
          </RouterLink>
        </section>
        <section
          v-if="published"
          class="lottery-screen__section"
          :aria-label="t('lottery.latest')"
        >
          <div class="lottery-screen__heading">
            <h2>{{ t('lottery.latest') }}</h2>
          </div>
          <p class="lottery-page__result-round">
            {{ t('lottery.roundCode', { code: published.code }) }} ·
            <time :datetime="published.drawTime">{{
              formatDateTime(published.drawTime, published.timeZone)
            }}</time>
          </p>
          <ul class="lottery-page__winners">
            <li
              v-for="winner in winners"
              :key="winner.number"
              class="lottery-page__winner"
            >
              <div class="lottery-page__award">
                <span>{{
                  t('lottery.tier', {
                    tier: t(lotteryTierMessageKeys[winner.tier]),
                  })
                }}</span>
                <strong>{{ formatPrizeAmount(winner.amount, locale) }}</strong>
              </div>
              <div class="lottery-page__identity">
                <span>{{ winner.phone }}</span>
                <strong>{{ winner.number }}</strong>
              </div>
            </li>
          </ul>
          <van-button
            v-if="published.winners.length > 3"
            block
            plain
            @click="allWinners = !allWinners"
          >
            {{ t(allWinners ? 'lottery.showFewer' : 'lottery.allWinners') }}
          </van-button>
        </section>
        <section v-if="activity" class="lottery-screen__section">
          <div class="lottery-screen__heading">
            <h2>{{ t('lottery.myNumbers') }}</h2>
            <RouterLink to="/lottery/history">
              {{ t('lottery.viewHistory')
              }}<van-icon name="arrow" aria-hidden="true" />
            </RouterLink>
          </div>
          <LotteryEntries :round-id="activity.id" />
        </section>
        <InvitationGuide v-if="activity" :text="t('lottery.moreNumbersHint')" />
        <section v-if="activity" class="lottery-screen__section">
          <div class="lottery-screen__heading">
            <h2>{{ t('lottery.howToEnter') }}</h2>
          </div>
          <InvitationSteps />
        </section>
      </template>
    </div>
    <LotteryActionBar v-if="!loading && !failed" :history="!activity" />
    <PrizeSheet v-model:show="prizeVisible" :prize="selectedPrize" />
  </main>
</template>

<style scoped lang="scss">
.lottery-page {
  &__inactive {
    padding: 50px 8px 20px;
    text-align: center;
  }

  &__inactive > .van-icon {
    margin-bottom: 14px;
    font-size: 64px;
    color: var(--color-primary);
  }

  &__inactive h1 {
    margin: 0;
    font-size: 25px;
    font-weight: 600;
    line-height: 1.3;
    letter-spacing: -0.03em;
    text-wrap: balance;
  }

  &__inactive p {
    margin: 15px 0 24px;
    font-size: 14px;
    line-height: 1.8;
    color: var(--color-text-2);
  }

  &__inactive .van-button {
    min-height: 50px;
    border-radius: var(--radius-button);
  }

  &__result-link {
    display: flex;
    gap: 14px;
    align-items: center;
    padding: 16px;
    margin-top: 22px;
    background: var(--color-recessed);
    border-radius: var(--radius-card);
  }

  &__result-link > .van-icon {
    font-size: 22px;
    color: var(--color-warning);
  }

  &__result-link > span {
    flex: 1;
    min-width: 0;
    font-size: 11px;
    color: var(--color-text-2);
    overflow-wrap: anywhere;
  }

  &__result-link strong {
    display: block;
    margin-top: 4px;
    font-size: 15px;
    color: var(--color-text);
  }

  &__hero h1 {
    max-width: 340px;
    margin: 18px auto 0;
    font-size: 26px;
    font-weight: 600;
    line-height: 1.3;
    text-align: center;
    letter-spacing: -0.03em;
    text-wrap: balance;
    white-space: pre-line;
  }

  &__round {
    display: flex;
    gap: 12px;
    align-items: baseline;
    justify-content: space-between;
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__round > span:first-child {
    overflow-wrap: anywhere;
  }

  &__round > span:last-child {
    flex-shrink: 0;
  }

  &__featured {
    margin: 14px 0 0;
    font-size: 13px;
    line-height: 1.6;
    color: var(--color-warning);
    text-align: center;
  }

  &__caption {
    margin: 8px 0 18px;
    font-size: 11px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__condition {
    max-width: 340px;
    margin: 0 auto 14px;
    font-size: 13px;
    line-height: 1.7;
    color: var(--color-text-2);
    text-align: center;
    white-space: pre-line;
  }

  &__invite {
    min-height: 50px;
    border-radius: var(--radius-button);
  }

  &__invite :deep(.van-button__text) {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    width: 100%;
  }

  &__facts {
    display: grid;
    grid-template-columns: 1.2fr 1fr;
    gap: 16px;
    padding: 16px 0;
    margin: 22px 0 0;
    border-top: 1px solid var(--color-edge);
    border-bottom: 1px solid var(--color-edge);
  }

  &__facts > div + div {
    padding-left: 16px;
    border-left: 1px solid var(--color-edge);
  }

  &__facts dt {
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__facts dd {
    margin: 6px 0 0;
    font-size: 19px;
    font-weight: 550;
    font-variant-numeric: tabular-nums;
    overflow-wrap: anywhere;
  }

  &__draw-fact {
    position: relative;
    padding-left: 27px;
  }

  &__draw-fact > .van-icon {
    position: absolute;
    top: 3px;
    left: 0;
    font-size: 18px;
    color: var(--color-text-2);
  }

  &__facts time {
    font-size: 19px;
  }

  &__facts small {
    display: block;
    margin-top: 3px;
    font-size: 10px;
    font-weight: 400;
    color: var(--color-text-2);
  }

  &__result-round {
    margin: 0 0 14px;
    font-size: 12px;
    line-height: 1.6;
    color: var(--color-text-2);
    overflow-wrap: anywhere;
  }

  &__winners {
    padding: 0;
    margin: 0;
    list-style: none;
  }

  &__winner {
    padding: 16px 0;
    border-top: 1px solid var(--color-edge);
  }

  &__award,
  &__identity {
    display: flex;
    flex-wrap: wrap;
    gap: 8px 12px;
    align-items: baseline;
    justify-content: space-between;
  }

  &__award strong {
    font-size: 22px;
    font-weight: 550;
    font-variant-numeric: tabular-nums;
    color: var(--color-primary);
    overflow-wrap: anywhere;
  }

  &__winner:first-child &__award strong {
    color: var(--color-warning);
  }

  &__identity {
    margin-top: 6px;
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    color: var(--color-text-2);
    overflow-wrap: anywhere;
  }

  &__identity strong {
    font-size: 18px;
    font-weight: 700;
    color: var(--color-text);
    letter-spacing: 0.04em;
  }
}
</style>
