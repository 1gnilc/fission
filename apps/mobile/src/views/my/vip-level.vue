<script setup lang="ts">
import { computed } from 'vue';
import { useI18n } from 'vue-i18n';

import shield from '#/assets/images/vip-shield.svg';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import {
  getNextVipProgress,
  useVipLevelFormat,
} from '#/components/vip-level/model';
import VipProgressBar from '#/components/vip-level/vip-progress-bar.vue';
import { useVipLevelProgress } from '#/composables/use-vip-level-progress';
import { compareMoneyStrings } from '#/utils/money';

const { locale, t } = useI18n();
const format = useVipLevelFormat();
const { loadProgress, state } = useVipLevelProgress();
const progress = computed(() =>
  state.value.kind === 'ready' ? state.value.progress : undefined,
);
const next = computed(
  () => progress.value && getNextVipProgress(progress.value),
);

const bonuses = computed(() => {
  const rates = new Map<number, string>();
  for (const rule of progress.value?.rules ?? []) {
    if (compareMoneyStrings(rule.vipBonusRate, '0') > 0) {
      rates.set(rule.vipLevel, `${rule.vipBonusRate}%`);
    }
  }
  return rates;
});
const currentBonus = computed(
  () => progress.value && bonuses.value.get(progress.value.vipLevel),
);

function formatPercentage(value: number) {
  return new Intl.NumberFormat(locale.value, {
    maximumFractionDigits: 2,
    style: 'percent',
  }).format(value / 100);
}
</script>

<template>
  <main class="mobile-page vip-level-page">
    <NavBar
      left-arrow
      left-arrow-fallback="/my"
      show-theme
      :title="t('vipLevel.title')"
    />
    <div class="mobile-page__content vip-level-page__content">
      <van-loading v-if="state.kind === 'loading'" vertical>
        {{ t('vipLevel.loading') }}
      </van-loading>
      <EmptyState
        v-else-if="state.kind === 'unavailable'"
        :description="t('vipLevel.loadFailed')"
      >
        <van-button size="small" type="primary" @click="loadProgress">
          {{ t('vipLevel.retry') }}
        </van-button>
      </EmptyState>
      <template v-else-if="progress">
        <section class="vip-level-page__hero">
          <div class="vip-level-page__identity">
            <div class="vip-level-page__status">
              <p class="vip-level-page__current">{{ t('vipLevel.current') }}</p>
              <h1 class="vip-level-page__level">
                {{ format.level(progress.vipLevel) }}
              </h1>
              <p class="vip-level-page__experience">
                {{
                  t('vipLevel.experienceTotal', {
                    experience: format.experience(progress.vipExperience),
                  })
                }}
              </p>
              <p v-if="currentBonus" class="vip-level-page__bonus">
                <van-icon name="star-o" aria-hidden="true" />
                {{ t('vipLevel.currentBonus') }}
                <strong>{{ currentBonus }}</strong>
              </p>
            </div>
            <img
              class="vip-level-page__shield"
              :src="shield"
              width="105"
              height="97"
              alt=""
            />
          </div>
          <template v-if="next">
            <VipProgressBar :percentage="next.percentage" />
            <div class="vip-level-page__progress">
              <span>{{
                t('vipLevel.remaining', {
                  experience: format.experience(next.remainingExperience),
                  level: format.level(next.nextVipLevel),
                })
              }}</span>
              <span>{{ formatPercentage(next.percentage) }}</span>
            </div>
          </template>
          <p v-else class="vip-level-page__progress">
            {{
              t(
                progress.rules.length === 0
                  ? 'vipLevel.pending'
                  : 'vipLevel.maxReached',
              )
            }}
          </p>
        </section>

        <div v-if="progress.rules.length" class="vip-level-page__rules">
          <table>
            <thead>
              <tr>
                <th scope="col">{{ t('vipLevel.title') }}</th>
                <th scope="col">{{ t('vipLevel.threshold') }}</th>
                <th v-if="bonuses.size" scope="col">
                  {{ t('vipLevel.bonus') }}
                </th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="rule in progress.rules"
                :key="rule.vipLevel"
                :class="{
                  'vip-level-page__rule--current':
                    rule.vipLevel === progress.vipLevel,
                }"
                :aria-current="
                  rule.vipLevel === progress.vipLevel ? 'true' : undefined
                "
              >
                <th scope="row">
                  <span class="vip-level-page__rule-level">
                    <van-icon
                      v-if="rule.vipLevel < progress.vipLevel"
                      class="vip-level-page__complete"
                      name="success"
                      aria-hidden="true"
                    />
                    <van-icon
                      v-else-if="rule.vipLevel === progress.vipLevel"
                      name="star-o"
                      aria-hidden="true"
                    />
                    <span
                      v-else
                      class="vip-level-page__dot"
                      aria-hidden="true"
                    ></span>
                    <span class="vip-level-page__rule-name">
                      <span>{{ format.level(rule.vipLevel) }}</span>
                      <span
                        v-if="rule.vipLevel === progress.vipLevel"
                        class="vip-level-page__rule-label"
                      >
                        {{ t('vipLevel.current') }}
                      </span>
                      <span
                        v-else-if="rule.vipLevel === progress.nextVipLevel"
                        class="vip-level-page__rule-label"
                      >
                        {{ t('vipLevel.next') }}
                      </span>
                    </span>
                  </span>
                </th>
                <td>{{ format.experience(rule.experienceThreshold) }}</td>
                <td v-if="bonuses.size" class="vip-level-page__rate">
                  {{ bonuses.get(rule.vipLevel) ?? '—' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <section v-if="bonuses.size" class="vip-level-page__explanation">
          <h2>{{ t('vipLevel.bonusTitle') }}</h2>
          <p>{{ t('vipLevel.bonusExplanation') }}</p>
          <p class="vip-level-page__example">
            {{ t('vipLevel.bonusExample') }}
          </p>
        </section>

        <section class="vip-level-page__explanation">
          <h2>{{ t('vipLevel.howToEarn') }}</h2>
          <p>{{ t('vipLevel.explanation') }}</p>
        </section>

        <van-button block type="primary" :to="{ name: 'market' }">
          {{ t('vipLevel.buyProducts') }}
          <van-icon name="arrow" aria-hidden="true" />
        </van-button>
      </template>
    </div>
  </main>
</template>

<style scoped lang="scss">
@use '../../components/vip-level/surface';

.vip-level-page {
  &__content {
    display: grid;
    gap: 12px;
  }

  &__hero {
    padding: 16px 18px;
    border-radius: var(--radius-card);

    @include surface.surface;
  }

  &__identity {
    display: flex;
    gap: 8px;
    align-items: start;
    justify-content: space-between;
    margin-bottom: 8px;
  }

  &__status {
    min-width: 0;
    overflow-wrap: anywhere;
  }

  &__current {
    margin: 0 0 3px;
    font-size: 12px;
    color: var(--vip-muted);
  }

  &__level {
    margin: 0;
    font-size: clamp(24px, 7.5vw, 32px);
    font-weight: 650;
    line-height: 1.2;
    color: var(--vip-gold);
  }

  &__experience {
    margin: 14px 0 0;
    font-size: 14px;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
    line-height: 1.4;
  }

  &__bonus {
    display: flex;
    flex-wrap: wrap;
    gap: 2px 5px;
    align-items: center;
    margin: 5px 0 0;
    font-size: 13px;
    color: var(--vip-gold);

    strong {
      font-size: 16px;
      font-variant-numeric: tabular-nums;
    }
  }

  &__shield {
    width: clamp(72px, 25vw, 105px);
    height: auto;
    filter: drop-shadow(0 5px 6px #0819195c);
  }

  &__progress {
    display: flex;
    gap: 6px 10px;
    align-items: baseline;
    justify-content: space-between;
    margin: 8px 0 0;
    font-size: 12px;
    font-variant-numeric: tabular-nums;
    color: var(--vip-muted);
    overflow-wrap: anywhere;

    > span:last-child {
      flex: none;
      white-space: nowrap;
    }
  }

  &__explanation {
    padding: 0 1px;

    h2 {
      margin: 0 0 2px;
      font-size: 14px;
      font-weight: 600;
    }

    p {
      margin: 0;
      font-size: 13px;
      line-height: 1.6;
      color: var(--color-text-2);
    }
  }

  &__explanation &__example {
    padding: 9px 12px;
    margin-top: 7px;
    color: var(--color-text);
    background: var(--color-recessed);
    border-radius: 10px;
  }

  &__rules {
    padding: 6px clamp(6px, 2.4vw, 12px) 8px;
    background: var(--color-surface);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);

    table {
      width: 100%;
      font-size: 14px;
      font-variant-numeric: tabular-nums;
      overflow-wrap: anywhere;
      border-spacing: 0;
      border-collapse: separate;
    }

    th,
    td {
      padding: 7px 3px;
      border-bottom: 1px solid var(--color-edge);
    }

    th {
      font-weight: 550;
      text-align: left;
    }

    td,
    thead th:not(:first-child) {
      text-align: right;
    }

    thead th {
      font-size: 12px;
      font-weight: 400;
      color: var(--color-text-2);
    }

    td + td {
      padding-left: 12px;
    }

    tbody tr:last-child :is(th, td) {
      border-bottom: 0;
    }
  }

  &__rule-level {
    display: flex;
    gap: 6px;
    align-items: center;
  }

  &__rule-name {
    display: flex;
    flex-wrap: wrap;
    gap: 0 5px;
    align-items: baseline;

    @media (max-width: 380px) {
      flex-direction: column;
    }

    > span:first-child {
      white-space: nowrap;
    }
  }

  &__rate {
    font-weight: 550;
    white-space: nowrap;
  }

  &__rule-label {
    min-width: 0;
    font-size: 11px;
    font-weight: 550;
  }

  &__rule--current {
    color: var(--color-warning);
    background: var(--color-recessed);

    th {
      border-radius: 7px 0 0 7px;
    }

    td:last-child {
      border-radius: 0 7px 7px 0;
    }
  }

  &__complete {
    color: var(--color-success);
  }

  &__dot {
    display: inline-grid;
    flex: 0 0 14px;
    place-items: center;

    &::before {
      width: 6px;
      height: 6px;
      content: '';
      background: var(--color-border);
      border-radius: 50%;
    }
  }
}
</style>
