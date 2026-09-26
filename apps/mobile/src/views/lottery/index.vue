<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getLotteryActivity, getLotteryPublished } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';

import LotteryEntries from './entries.vue';
import { lotteryProgressMessageKeys } from './message-keys';

const { t, locale } = useI18n();
const auth = useAuthStore();
const activity = ref<LotteryApi.Activity | null>(null);
const published = ref<LotteryApi.Published | null>(null);
const loading = ref(false);
const failed = ref(false);
const entriesVersion = ref(0);

async function refresh() {
  if (loading.value || !auth.authenticated) return;
  loading.value = true;
  failed.value = false;
  try {
    const [current, results] = await Promise.all([
      getLotteryActivity(),
      getLotteryPublished(),
    ]);
    activity.value = current;
    published.value = results;
    entriesVersion.value++;
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}

watch(
  () => auth.authenticated,
  (authenticated) => {
    if (authenticated) void refresh();
  },
  { immediate: true },
);
</script>

<template>
  <main class="mobile-page lottery-page">
    <NavBar left-arrow :title="t('lottery.title')" />
    <div class="mobile-page__content lottery-page__content">
      <div class="lottery-page__toolbar">
        <RouterLink class="lottery-page__history" to="/lottery/history">
          {{ t('lottery.history') }}
          <van-icon name="arrow" aria-hidden="true" />
        </RouterLink>
        <van-button
          icon="replay"
          size="small"
          plain
          :loading="loading"
          :aria-label="t('lottery.refresh')"
          @click="refresh"
        />
      </div>
      <van-skeleton v-if="loading && !activity" title :row="5" />
      <EmptyState v-else-if="failed" :description="t('lottery.loadFailed')">
        <van-button plain @click="refresh">{{ t('lottery.retry') }}</van-button>
      </EmptyState>
      <template v-else>
        <section v-if="activity" class="lottery-page__round">
          <header class="lottery-page__header">
            <h1 class="mobile-page__heading lottery-page__name">
              {{ activity.name }}
            </h1>
            <span class="lottery-page__progress">{{
              t(lotteryProgressMessageKeys[activity.progressStatus])
            }}</span>
          </header>
          <dl class="lottery-page__schedule">
            <div>
              <dt>{{ t('lottery.starts') }}</dt>
              <dd>
                <time :datetime="activity.startTime">{{
                  formatDateTime(activity.startTime)
                }}</time>
              </dd>
            </div>
            <div>
              <dt>{{ t('lottery.draws') }}</dt>
              <dd>
                <time :datetime="activity.drawTime">{{
                  formatDateTime(activity.drawTime)
                }}</time>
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
          <p class="lottery-page__rule">{{ t('lottery.rule') }}</p>
          <RouterLink class="lottery-page__invite" to="/invite">
            {{ t('lottery.invite') }}
            <van-icon name="arrow" aria-hidden="true" />
          </RouterLink>
          <section class="lottery-page__section">
            <h2>{{ t('lottery.prizes') }}</h2>
            <ul class="lottery-page__prizes">
              <li
                v-for="prize in activity.prizes"
                :key="prize.tier"
                class="lottery-page__prize"
              >
                <div>
                  <strong v-text="t('lottery.tier', { tier: prize.tier })">
                  </strong>
                  <span v-text="t('lottery.slots', { count: prize.slotCount })">
                  </span>
                </div>
                <strong
                  :aria-label="`${t('lottery.perWin')} ${formatNairaString(prize.amount, locale)}`"
                  v-text="formatNairaString(prize.amount, locale)"
                >
                </strong>
              </li>
            </ul>
          </section>
          <section class="lottery-page__section">
            <h2>{{ t('lottery.myNumbers') }}</h2>
            <LotteryEntries :key="entriesVersion" :round-id="activity.id" />
          </section>
        </section>
        <EmptyState v-else :description="t('lottery.noActivity')">
          <p class="lottery-page__rule">
            {{ t('lottery.noActivityHint') }}
          </p>
        </EmptyState>
        <section
          v-if="published"
          class="lottery-page__section"
          :aria-label="t('lottery.latest')"
        >
          <h2>{{ t('lottery.latest') }}</h2>
          <p class="lottery-page__result-name">
            {{ published.name }}
            <time :datetime="published.drawTime">{{
              formatDateTime(published.drawTime)
            }}</time>
          </p>
          <ul class="lottery-page__results">
            <li
              v-for="winner in published.winners"
              :key="winner.number"
              class="lottery-page__result"
            >
              <div>
                <strong v-text="t('lottery.tier', { tier: winner.tier })">
                </strong>
                <span v-text="winner.phone"> </span>
              </div>
              <div>
                <span class="lottery-page__number" v-text="winner.number">
                </span>
                <strong v-text="formatNairaString(winner.amount, locale)">
                </strong>
              </div>
            </li>
          </ul>
        </section>
      </template>
    </div>
  </main>
</template>

<style scoped lang="scss">
.lottery-page {
  &__content {
    display: grid;
    gap: var(--space-section);
    padding-top: 16px;
  }

  &__toolbar,
  &__history,
  &__invite {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
  }

  &__history,
  &__invite {
    min-height: 44px;
    color: var(--color-primary);
  }

  &__toolbar > .van-button {
    min-width: 44px;
    min-height: 44px;
  }

  &__header {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: baseline;
  }

  &__name {
    flex: 1 1 180px;
    overflow-wrap: anywhere;
  }

  &__progress {
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__schedule {
    display: grid;
    gap: 12px;
    padding: 18px;
    margin: 20px 0;
    background: var(--color-recessed);
    border-radius: var(--radius-card);
  }

  &__schedule > div {
    display: flex;
    flex-wrap: wrap;
    gap: 4px 12px;
    justify-content: space-between;
  }

  &__schedule dt,
  &__rule,
  &__result-name {
    color: var(--color-text-2);
  }

  &__schedule dd {
    margin: 0;
    font-variant-numeric: tabular-nums;
  }

  &__rule {
    margin: 0;
    line-height: 1.65;
  }

  &__invite {
    justify-content: flex-start;
    margin-top: 8px;
  }

  &__section {
    margin-top: 28px;
  }

  &__section h2 {
    margin: 0 0 12px;
    font-size: 20px;
    font-weight: 550;
  }

  &__prizes,
  &__results {
    padding: 0;
    margin: 0;
    list-style: none;
  }

  &__prize,
  &__result {
    display: flex;
    gap: 16px;
    align-items: center;
    justify-content: space-between;
    padding: 14px 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &__prize > div,
  &__result > div {
    display: grid;
    gap: 5px;
    min-width: 0;
  }

  &__prize span,
  &__result-name time {
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__prize > strong,
  &__result strong {
    font-variant-numeric: tabular-nums;
    overflow-wrap: anywhere;
  }

  &__result > div:last-child {
    text-align: right;
  }

  &__result-name time {
    display: block;
    margin-top: 4px;
  }

  &__number {
    font-variant-numeric: tabular-nums;
    overflow-wrap: anywhere;
  }
}
</style>
