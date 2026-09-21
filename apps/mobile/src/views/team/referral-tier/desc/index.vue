<script setup lang="ts">
import type { ReferralTier } from '../model';

import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

import { getReferralTierRules, getTeamOverview, ReferralApi } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

import {
  DEFAULT_REFERRAL_TIER,
  isReferralTier,
  REFERRAL_TIER_DESCRIPTIONS,
  REFERRAL_TIER_ICONS,
  REFERRAL_TIERS,
} from '../model';

const route = useRoute();
const { t } = useI18n();
const loading = ref(false);
const loadError = ref(false);
const rules = ref<ReferralApi.TierRule[]>([]);
const currentTier = ref<ReferralApi.Tier>('REGULAR');
const qualifiedDirectReferralCount = ref(0);
type TierProgressStatus = 'current' | 'reached' | 'unreached';
const referralTierMessageKeys = {
  DIAMOND: 'team.referralTier.diamond',
  GOLD: 'team.referralTier.gold',
  PLATINUM: 'team.referralTier.platinum',
  REGULAR: 'team.referralTier.regular',
} as const satisfies Record<ReferralApi.Tier, string>;
const tierProgressStatusMessageKeys = {
  current: 'team.referralTier.status.current',
  reached: 'team.referralTier.status.reached',
  unreached: 'team.referralTier.status.unreached',
} as const satisfies Record<TierProgressStatus, string>;

const tier = computed<ReferralTier>(() => {
  const value = route.query.tier;

  return isReferralTier(value) ? value : DEFAULT_REFERRAL_TIER;
});
const description = computed(() => REFERRAL_TIER_DESCRIPTIONS[tier.value]);
const tierName = computed(() => t(description.value.name));
const rule = computed(() =>
  rules.value.find((item) => item.tier === tier.value.toUpperCase()),
);
const rate = computed(() => rule.value?.rate ?? '--');
const referrals = computed(() => rule.value?.threshold ?? '--');

function resolveTierStatus(
  index: number,
  currentIndex: number,
): TierProgressStatus {
  if (index < currentIndex) return 'reached';
  if (index === currentIndex) return 'current';
  return 'unreached';
}

const tierStatuses = computed(() => {
  const currentIndex = ReferralApi.Tiers.indexOf(currentTier.value);

  return ReferralApi.Tiers.map((item, index) => {
    const committedRule = rules.value.find((rule) => rule.tier === item);
    const threshold = Number(committedRule?.threshold ?? 0);
    return {
      count: qualifiedDirectReferralCount.value,
      key: item,
      name: referralTierMessageKeys[item],
      progress:
        threshold === 0
          ? 100
          : Math.min(
              100,
              Math.round(
                (qualifiedDirectReferralCount.value / threshold) * 100,
              ),
            ),
      rate: committedRule?.rate ?? '--',
      status: resolveTierStatus(index, currentIndex),
      threshold,
    } as const;
  });
});

async function loadRules() {
  if (loading.value) return;
  loading.value = true;
  loadError.value = false;
  try {
    const [committedRules, overview] = await Promise.all([
      getReferralTierRules(),
      getTeamOverview(),
    ]);
    rules.value = committedRules;
    currentTier.value = overview.referralTier ?? 'REGULAR';
    qualifiedDirectReferralCount.value = Number(
      overview.qualifiedDirectReferralCount,
    );
  } catch {
    loadError.value = true;
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void loadRules();
});
</script>

<template>
  <main
    class="mobile-page referral-tier-desc-page"
    :class="`referral-tier-desc-page--${tier}`"
  >
    <NavBar left-arrow :title="t('team.referralTier.title')">
      <template #right>
        <van-loading v-if="loading" size="18" />
        <button
          v-else-if="loadError"
          class="referral-tier-desc-page__retry"
          type="button"
          data-tier-retry
          :aria-label="t('team.referralTier.retry')"
          @click="loadRules"
        >
          <van-icon name="replay" aria-hidden="true" />
        </button>
      </template>
    </NavBar>

    <div class="referral-tier-desc-page__content">
      <nav
        class="referral-tier-desc-page__tabs"
        :aria-label="t('team.referralTier.title')"
      >
        <RouterLink
          v-for="item in REFERRAL_TIERS"
          replace
          :key="item"
          class="referral-tier-desc-page__tab"
          :class="{ 'referral-tier-desc-page__tab--active': tier === item }"
          :aria-current="tier === item ? 'page' : undefined"
          :to="{ name: 'referral-tier-desc', query: { tier: item } }"
        >
          {{ t(REFERRAL_TIER_DESCRIPTIONS[item].name) }}
        </RouterLink>
      </nav>
      <header class="referral-tier-desc-page__hero">
        <div class="referral-tier-desc-page__identity">
          <img
            class="referral-tier-desc-page__badge"
            :src="REFERRAL_TIER_ICONS[tier]"
            alt=""
          />
          <div class="referral-tier-desc-page__identity-copy">
            <h1 class="referral-tier-desc-page__tier-name">{{ tierName }}</h1>
            <p class="referral-tier-desc-page__benefit-title">
              {{ t('team.referralTier.benefits', { tier: tierName }) }}
            </p>
          </div>
        </div>

        <dl class="referral-tier-desc-page__metrics">
          <div class="referral-tier-desc-page__metric">
            <dt class="referral-tier-desc-page__metric-label">
              {{ t('team.referralTier.referralBonus') }}
            </dt>
            <dd class="referral-tier-desc-page__metric-value">{{ rate }}%</dd>
          </div>
          <div class="referral-tier-desc-page__metric">
            <dt class="referral-tier-desc-page__metric-label">
              {{ t('team.referralTier.validL1Members') }}
            </dt>
            <dd class="referral-tier-desc-page__metric-value">
              {{ referrals }}
            </dd>
          </div>
        </dl>

        <p class="referral-tier-desc-page__benefit">
          {{ t(description.benefit, { rate }) }}
        </p>
      </header>

      <section
        class="referral-tier-desc-page__status"
        :aria-label="t('team.referralTier.progressTitle')"
      >
        <h2 class="referral-tier-desc-page__status-title">
          {{ t('team.referralTier.progressTitle') }}
        </h2>
        <ol class="referral-tier-desc-page__status-list">
          <li
            v-for="item in tierStatuses"
            :key="item.key"
            class="referral-tier-desc-page__status-item"
            :class="[
              `referral-tier-desc-page__status-item--${item.status}`,
              `referral-tier-desc-page__status-item--${item.key.toLowerCase()}`,
            ]"
            :data-tier-status="item.status"
          >
            <div class="referral-tier-desc-page__status-heading">
              <strong>{{ t(item.name) }}</strong>
              <span>{{ t(tierProgressStatusMessageKeys[item.status]) }}</span>
            </div>
            <div class="referral-tier-desc-page__status-metrics">
              <span>{{ item.rate }}%</span>
              <span>
                {{
                  t('team.referralTier.progressCount', {
                    count: item.count,
                    threshold: item.threshold,
                  })
                }}
              </span>
            </div>
            <van-progress
              :percentage="item.progress"
              :show-pivot="false"
              stroke-width="5"
            />
          </li>
        </ol>
        <p class="referral-tier-desc-page__rule-note">
          {{ t('team.referralTier.directReferralRule') }}
        </p>
        <p class="referral-tier-desc-page__rule-note">
          {{ t('team.referralTier.noAutomaticDecrease') }}
        </p>
      </section>

      <article class="referral-tier-desc-page__details">
        <section class="referral-tier-desc-page__section">
          <h2 class="referral-tier-desc-page__heading">
            <van-icon name="friends-o" aria-hidden="true" />
            <span>
              {{ t(description.applicationHeading, { tier: tierName }) }}
            </span>
          </h2>

          <div class="referral-tier-desc-page__steps">
            <p class="referral-tier-desc-page__step">
              {{
                t('team.referralTier.inviteRequirement', {
                  referrals,
                })
              }}
            </p>
            <p class="referral-tier-desc-page__step">
              {{ t('team.referralTier.groupRequirement') }}
            </p>
            <p class="referral-tier-desc-page__step">
              {{ t('team.referralTier.screenshotRequirement') }}
            </p>
          </div>
        </section>

        <section class="referral-tier-desc-page__section">
          <h2 class="referral-tier-desc-page__heading">
            <van-icon name="calendar-o" aria-hidden="true" />
            <span>{{ t('team.referralTier.dailyCheckInRequirements') }}</span>
          </h2>

          <p class="referral-tier-desc-page__check-in-intro">
            {{ t('team.referralTier.dailyScreenshotRequirement') }}
          </p>
          <ul class="referral-tier-desc-page__screenshot-list">
            <li class="referral-tier-desc-page__screenshot-item">
              <van-icon name="passed" aria-hidden="true" />
              <span>{{ t('team.referralTier.workScreenshot') }}</span>
            </li>
            <li class="referral-tier-desc-page__screenshot-item">
              <van-icon name="passed" aria-hidden="true" />
              <span>{{ t('team.referralTier.incomeScreenshot') }}</span>
            </li>
            <li class="referral-tier-desc-page__screenshot-item">
              <van-icon name="passed" aria-hidden="true" />
              <span>{{ t('team.referralTier.teamScreenshot') }}</span>
            </li>
            <li class="referral-tier-desc-page__screenshot-item">
              <van-icon name="passed" aria-hidden="true" />
              <span>{{ t('team.referralTier.withdrawalScreenshot') }}</span>
            </li>
          </ul>
        </section>

        <aside class="referral-tier-desc-page__notice">
          <van-icon
            class="referral-tier-desc-page__notice-icon"
            name="warning-o"
            aria-hidden="true"
          />
          <p class="referral-tier-desc-page__notice-copy">
            {{
              t(description.downgradeNote, {
                downgradeTarget: t(description.downgradeTarget),
                tier: tierName,
              })
            }}
          </p>
        </aside>
      </article>
    </div>
  </main>
</template>

<style scoped lang="scss">
.referral-tier-desc-page {
  --referral-tier-accent: var(--tier-gold);
  --van-progress-color: var(--referral-tier-accent);

  background: var(--color-page-gradient);

  &--platinum {
    --referral-tier-accent: var(--tier-platinum);
  }

  &--diamond {
    --referral-tier-accent: var(--tier-diamond);
  }

  &__content {
    display: grid;
    gap: 22px;
    padding: 16px var(--page-inset) max(28px, env(safe-area-inset-bottom));
  }

  &__retry {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    font-size: 20px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__tabs {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 4px;
    padding: 4px;
    background: var(--color-recessed);
    border-radius: 12px;
  }

  &__tab {
    display: grid;
    place-items: center;
    min-height: 44px;
    padding: 8px 4px;
    font-size: 14px;
    color: var(--color-text-2);
    text-decoration: none;
    border-radius: 9px;
  }

  &__tab--active {
    font-weight: 600;
    color: var(--color-text);
    background: var(--color-surface-solid);
    box-shadow: var(--shadow-panel);
  }

  &__hero {
    padding: 22px;
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
  }

  &__identity {
    display: flex;
    gap: 16px;
    align-items: center;
  }

  &__badge {
    flex: 0 0 auto;
    width: 88px;
    height: 88px;
    object-fit: contain;
  }

  &__identity-copy {
    min-width: 0;
  }

  &__tier-name {
    margin: 0;
    font-size: 29px;
    font-weight: 600;
    line-height: 1.2;
    color: var(--referral-tier-accent);
  }

  &__benefit-title {
    margin: 8px 0 0;
    font-size: 13px;
    line-height: 1.5;
    color: var(--color-text-2);
  }

  &__metrics {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 18px;
    padding-top: 20px;
    margin: 18px 0 0;
    border-top: 1px solid var(--color-edge);
  }

  &__metric {
    min-width: 0;
  }

  &__metric-label {
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);
  }

  &__metric-value {
    margin: 6px 0 0;
    font-size: 30px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    color: var(--referral-tier-accent);
  }

  &__benefit {
    margin: 18px 0 0;
    font-size: 14px;
    line-height: 1.65;
    color: var(--color-text-2);
  }

  &__status-title {
    margin: 0 0 6px;
    font-size: 20px;
    font-weight: 600;
  }

  &__status-list {
    padding: 0;
    margin: 0;
    list-style: none;
  }

  &__status-item {
    --status-color: var(--color-text-2);
    --van-progress-color: var(--status-color);

    padding: 16px 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &__status-item--gold {
    --status-color: var(--tier-gold);
  }

  &__status-item--platinum {
    --status-color: var(--tier-platinum);
  }

  &__status-item--diamond {
    --status-color: var(--tier-diamond);
  }

  &__status-heading,
  &__status-metrics {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    font-size: 13px;
    line-height: 1.5;
  }

  &__status-heading strong {
    font-size: 16px;
    font-weight: 600;
    color: var(--status-color);
  }

  &__status-heading span {
    color: var(--color-text-2);
  }

  &__status-item--current &__status-heading span {
    font-weight: 600;
    color: var(--color-text);
  }

  &__status-metrics {
    margin: 8px 0 10px;
    color: var(--color-text-2);
  }

  &__rule-note {
    margin: 12px 0 0;
    font-size: 12px;
    line-height: 1.7;
    color: var(--color-text-2);
  }

  &__details {
    display: grid;
    gap: 22px;
  }

  &__heading {
    display: flex;
    gap: 10px;
    align-items: flex-start;
    margin: 0 0 12px;
    font-size: 17px;
    font-weight: 600;
    line-height: 1.5;
  }

  &__heading .van-icon {
    margin-top: 3px;
    font-size: 19px;
    color: var(--referral-tier-accent);
  }

  &__steps {
    display: grid;
    gap: 10px;
  }

  &__step,
  &__check-in-intro {
    margin: 0;
    font-size: 14px;
    line-height: 1.7;
    color: var(--color-text-2);
  }

  &__screenshot-list {
    display: grid;
    gap: 10px;
    padding: 0;
    margin: 14px 0 0;
    list-style: none;
  }

  &__screenshot-item {
    display: flex;
    gap: 10px;
    align-items: flex-start;
    font-size: 14px;
    line-height: 1.7;
    color: var(--color-text-2);
  }

  &__screenshot-item .van-icon {
    margin-top: 4px;
    color: var(--referral-tier-accent);
  }

  &__notice {
    display: flex;
    gap: 12px;
    padding: 16px;
    background: var(--color-recessed);
    border-radius: var(--radius-card);
  }

  &__notice-icon {
    margin-top: 3px;
    font-size: 18px;
    color: var(--color-warning);
  }

  &__notice-copy {
    margin: 0;
    font-size: 13px;
    line-height: 1.7;
    color: var(--color-text-2);
  }
}

@media (max-width: 359px) {
  .referral-tier-desc-page {
    &__hero {
      padding: 18px;
    }

    &__badge {
      width: 72px;
      height: 72px;
    }
  }
}
</style>
