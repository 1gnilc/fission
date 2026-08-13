<script setup lang="ts">
import type { ReferralTier } from '../model';

import { computed } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

import NavBar from '#/components/nav-bar/index.vue';

import {
  DEFAULT_REFERRAL_TIER,
  isReferralTier,
  REFERRAL_TIER_DESCRIPTIONS,
  REFERRAL_TIER_ICONS,
} from '../model';

const route = useRoute();
const { t } = useI18n();

const tier = computed<ReferralTier>(() => {
  const value = route.query.tier;

  return isReferralTier(value) ? value : DEFAULT_REFERRAL_TIER;
});
const description = computed(() => REFERRAL_TIER_DESCRIPTIONS[tier.value]);
const tierName = computed(() => t(description.value.name));
</script>

<template>
  <main
    class="mobile-page referral-tier-desc-page"
    :class="`referral-tier-desc-page--${tier}`"
  >
    <NavBar left-arrow :title="tierName" />

    <div class="referral-tier-desc-page__content">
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
            <dd class="referral-tier-desc-page__metric-value">
              {{ description.rate }}%
            </dd>
          </div>
          <div class="referral-tier-desc-page__metric">
            <dt class="referral-tier-desc-page__metric-label">
              {{ t('team.referralTier.validL1Members') }}
            </dt>
            <dd class="referral-tier-desc-page__metric-value">
              {{ description.referrals }}
            </dd>
          </div>
        </dl>

        <p class="referral-tier-desc-page__benefit">
          {{ t(description.benefit, { rate: description.rate }) }}
        </p>
      </header>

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
                  referrals: description.referrals,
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
  --referral-tier-accent: #d7a53b;
  --referral-tier-accent-soft: rgb(215 165 59 / 12%);

  background: var(--color-canvas);

  &--platinum {
    --referral-tier-accent: #8fa7bf;
    --referral-tier-accent-soft: rgb(143 167 191 / 14%);
  }

  &--diamond {
    --referral-tier-accent: #43b8c9;
    --referral-tier-accent-soft: rgb(67 184 201 / 13%);
  }

  &__content {
    min-height: calc(100dvh - var(--van-nav-bar-height));
    padding-bottom: max(28px, env(safe-area-inset-bottom));
  }

  &__hero {
    padding: 20px 18px 18px;
    background: var(--color-surface-deep);
    border-bottom: 1px solid var(--color-border);
  }

  &__identity {
    display: flex;
    gap: 14px;
    align-items: center;
  }

  &__badge {
    display: block;
    width: 68px;
    height: 68px;
    object-fit: cover;
    border: 1px solid color-mix(in srgb, var(--referral-tier-accent) 48%, white);
    border-radius: 8px;
    box-shadow: 0 10px 22px
      color-mix(in srgb, var(--referral-tier-accent) 20%, transparent);
  }

  &__identity-copy {
    min-width: 0;
  }

  &__tier-name {
    margin: 0;
    font-size: 25px;
    font-weight: 750;
    line-height: 1.15;
    color: var(--color-text);
    letter-spacing: 0;
  }

  &__benefit-title {
    margin: 6px 0 0;
    font-size: 13px;
    font-weight: 600;
    line-height: 1.35;
    color: var(--color-text-2);
  }

  &__metrics {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 1px;
    margin: 18px 0 0;
    overflow: hidden;
    background: var(--color-border);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__metric {
    display: flex;
    flex-direction: column-reverse;
    justify-content: center;
    min-width: 0;
    min-height: 82px;
    padding: 12px 14px;
    margin: 0;
    background: var(--color-surface);
  }

  &__metric-label {
    min-height: 32px;
    margin-top: 3px;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 12px;
    font-weight: 600;
    line-height: 1.35;
    color: var(--color-text-2);
  }

  &__metric-value {
    margin: 0;
    font-size: 29px;
    font-weight: 800;
    font-variant-numeric: tabular-nums;
    line-height: 1;
    color: var(--referral-tier-accent);
  }

  &__benefit {
    padding: 11px 12px;
    margin: 12px 0 0;
    font-size: 13px;
    font-weight: 650;
    line-height: 1.45;
    color: var(--color-text);
    background: var(--referral-tier-accent-soft);
    border-left: 3px solid var(--referral-tier-accent);
    border-radius: 0 6px 6px 0;
  }

  &__details {
    padding: 0 18px;
  }

  &__section {
    padding: 22px 0;
    border-bottom: 1px solid var(--color-border);
  }

  &__heading {
    display: flex;
    gap: 9px;
    align-items: flex-start;
    margin: 0 0 16px;
    font-size: 16px;
    font-weight: 750;
    line-height: 1.4;
    color: var(--color-text);
    letter-spacing: 0;

    :deep(.van-icon) {
      flex: 0 0 auto;
      margin-top: 2px;
      font-size: 19px;
      color: var(--referral-tier-accent);
    }
  }

  &__steps {
    display: grid;
    gap: 10px;
  }

  &__step {
    padding: 12px 13px;
    margin: 0;
    font-size: 14px;
    font-weight: 550;
    line-height: 1.55;
    color: var(--color-text);
    background: var(--color-surface-deep);
    border-left: 2px solid var(--referral-tier-accent);
    border-radius: 0 6px 6px 0;
  }

  &__check-in-intro {
    margin: 0;
    font-size: 14px;
    font-weight: 550;
    line-height: 1.55;
    color: var(--color-text);
  }

  &__screenshot-list {
    display: grid;
    gap: 9px;
    padding: 0;
    margin: 15px 0 0;
    list-style: none;
  }

  &__screenshot-item {
    display: grid;
    grid-template-columns: 20px minmax(0, 1fr);
    gap: 8px;
    align-items: start;
    font-size: 13px;
    font-weight: 600;
    line-height: 1.45;
    color: var(--color-text);

    :deep(.van-icon) {
      margin-top: 1px;
      font-size: 17px;
      color: #3ebd82;
    }
  }

  &__notice {
    display: grid;
    grid-template-columns: 22px minmax(0, 1fr);
    gap: 10px;
    padding: 15px;
    margin: 18px 0 0;
    color: var(--color-text);
    background: color-mix(in srgb, var(--color-warning) 10%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-warning) 42%, transparent);
    border-radius: 8px;
  }

  &__notice-icon {
    margin-top: 2px;
    font-size: 20px;
    color: var(--color-warning);
  }

  &__notice-copy {
    margin: 0;
    font-size: 13px;
    font-weight: 600;
    line-height: 1.55;
  }
}

@media (max-width: 359px) {
  .referral-tier-desc-page {
    &__hero,
    &__details {
      padding-right: 14px;
      padding-left: 14px;
    }

    &__badge {
      width: 60px;
      height: 60px;
    }

    &__tier-name {
      font-size: 22px;
    }

    &__metric {
      padding-right: 10px;
      padding-left: 10px;
    }

    &__metric-label {
      font-size: 11px;
    }
  }
}
</style>
