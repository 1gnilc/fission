<script setup lang="ts">
import type { ReferralTier } from '#/views/team/referral-tier/model';

import { computed, onMounted } from 'vue';
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';
import {
  REFERRAL_TIER_ICONS,
  REFERRAL_TIERS,
} from '#/views/team/referral-tier/model';

interface QuickAction {
  icon: string;
  label: string;
  to?: string;
}

const { t, locale } = useI18n();
const auth = useAuthStore();

const accountSummary = computed(() => [
  { amount: auth.userInfo?.balance ?? '0.00', label: 'my.balance' },
  { amount: auth.userInfo?.depositTotal ?? '0.00', label: 'my.depositTotal' },
  {
    amount: auth.userInfo?.withdrawTotal ?? '0.00',
    label: 'my.withdrawalTotal',
  },
]);
onMounted(() => {
  if (auth.authenticated) void auth.getUserInfo().catch(() => undefined);
});

const quickActions: QuickAction[] = [
  {
    icon: 'down',
    label: 'my.deposit',
    to: '/fund/deposit',
  },
  {
    icon: 'upgrade',
    label: 'my.withdraw',
    to: '/fund/withdraw',
  },
  {
    icon: 'credit-pay',
    label: 'my.bank',
    to: '/my/bank-account',
  },
  {
    icon: 'orders-o',
    label: 'my.balanceDetails',
    to: '/fund/ledger',
  },
];

const menuItems: QuickAction[] = [
  { icon: 'friends-o', label: 'my.invite', to: '/invite' },
  { icon: 'gift-o', label: 'my.lottery' },
  { icon: 'shield-o', label: 'my.security', to: '/my/security' },
  {
    icon: 'hotel-o',
    label: 'my.companyProfile',
    to: '/my/about-us',
  },
];

const tierItems: Record<ReferralTier, Pick<QuickAction, 'label'>> = {
  gold: {
    label: 'my.gold',
  },
  platinum: {
    label: 'my.platinum',
  },
  diamond: {
    label: 'my.diamond',
  },
};
const tiers = REFERRAL_TIERS.map((tier) => ({
  ...tierItems[tier],
  kind: tier,
  icon: REFERRAL_TIER_ICONS[tier],
  to: { name: 'referral-tier-desc', query: { tier } },
}));

async function logout() {
  try {
    await showConfirmDialog({
      cancelButtonText: t('my.cancel'),
      confirmButtonText: t('my.confirm'),
      message: t('my.logoutConfirm'),
      title: t('my.logout'),
    });
  } catch {
    return;
  }
  await auth.logout(false);
}
function showComingSoon() {
  showToast(t('my.comingSoon'));
}
</script>

<template>
  <main class="mobile-page my-page">
    <NavBar locale :title="t('my.title')" />
    <header class="mobile-page__title-group">
      <h1 class="mobile-page__heading">{{ t('my.title') }}</h1>
    </header>
    <div class="mobile-page__content my-page__content">
      <section class="my-page__profile" :aria-label="t('my.account')">
        <RouterLink
          class="my-page__avatar"
          :aria-label="t('setting.open')"
          to="/my/setting"
        >
          <img
            v-if="auth.userInfo?.avatarUrl"
            class="my-page__avatar-image"
            :src="auth.userInfo?.avatarUrl"
          />
          <span v-else aria-hidden="true">{{
            auth.userInfo?.nickname.slice(0, 1) || 'QI'
          }}</span>
        </RouterLink>
        <div class="my-page__identity">
          <strong class="my-page__name">{{
            auth.userInfo?.nickname || t('my.account')
          }}</strong>
          <span class="my-page__account-number">{{
            auth.userInfo
              ? `+${auth.userInfo.dialCode} ${auth.userInfo.phone}`
              : '-'
          }}</span>
        </div>
        <RouterLink
          class="my-page__settings"
          :aria-label="t('setting.open')"
          to="/my/setting"
        >
          <van-icon
            class="my-page__settings-icon"
            name="setting-o"
            aria-hidden="true"
          />
        </RouterLink>
      </section>
      <section class="my-page__overview">
        <dl class="my-page__summary" :aria-label="t('my.accountSummary')">
          <div
            v-for="item in accountSummary"
            :key="item.label"
            class="my-page__summary-item"
          >
            <dt class="my-page__summary-label">{{ t(item.label) }}</dt>
            <dd class="my-page__summary-value">
              {{ formatNairaString(item.amount, locale) }}
            </dd>
          </div>
        </dl>
        <section
          class="my-page__quick-actions"
          :aria-label="t('my.quickActions')"
        >
          <template v-for="item in quickActions" :key="item.label">
            <RouterLink
              v-if="item.to"
              class="my-page__quick-action"
              :to="item.to"
            >
              <van-icon
                class="my-page__quick-icon"
                :name="item.icon"
                aria-hidden="true"
              />
              <span class="my-page__quick-label" v-text="t(item.label)"> </span>
            </RouterLink>
            <button v-else class="my-page__quick-action" type="button">
              <van-icon
                class="my-page__quick-icon"
                :name="item.icon"
                aria-hidden="true"
              />
              <span class="my-page__quick-label" v-text="t(item.label)"> </span>
            </button>
          </template>
        </section>
      </section>
      <h2 class="my-page__section-title">{{ t('my.services') }}</h2>
      <nav class="my-page__menu" :aria-label="t('my.services')">
        <template v-for="item in menuItems" :key="item.label">
          <RouterLink v-if="item.to" class="my-page__menu-item" :to="item.to">
            <van-icon
              class="my-page__menu-icon"
              :name="item.icon"
              aria-hidden="true"
            />
            <span class="my-page__menu-label" v-text="t(item.label)"> </span>
            <van-icon
              class="my-page__menu-arrow"
              name="arrow"
              aria-hidden="true"
            />
          </RouterLink>
          <button
            v-else
            class="my-page__menu-item"
            type="button"
            @click="showComingSoon"
          >
            <van-icon
              class="my-page__menu-icon"
              :name="item.icon"
              aria-hidden="true"
            />
            <span class="my-page__menu-label" v-text="t(item.label)"> </span>
            <small class="my-page__coming-soon">{{ t('my.comingSoon') }}</small>
            <van-icon
              class="my-page__menu-arrow"
              name="arrow"
              aria-hidden="true"
            />
          </button>
        </template>
      </nav>
      <section class="my-page__tiers" :aria-label="t('my.tiers')">
        <RouterLink
          v-for="tier in tiers"
          :key="tier.label"
          class="my-page__tier"
          :class="`my-page__tier--${tier.kind}`"
          :to="tier.to"
        >
          <img
            class="my-page__tier-icon"
            :src="tier.icon"
            width="44"
            height="44"
            alt=""
          />
          <span class="my-page__tier-label" v-text="t(tier.label)"> </span>
        </RouterLink>
      </section>
      <button class="my-page__logout" type="button" @click="logout">
        {{ t('my.logout') }}
      </button>
    </div>
  </main>
</template>

<style scoped lang="scss">
.my-page {
  &__content {
    display: grid;
    gap: 18px;
    padding: 16px var(--page-inset) 24px;
  }

  &__profile {
    display: grid;
    grid-template-columns: 56px minmax(0, 1fr) 44px;
    gap: 14px;
    align-items: center;
    padding: 10px 0 14px;
  }

  &__avatar {
    display: grid;
    place-items: center;
    width: 58px;
    height: 58px;
    overflow: hidden;
    font-size: 25px;
    color: var(--color-text);
    text-decoration: none;
    background: var(--color-surface-soft);
    border-radius: 50%;

    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
    }
  }

  &__account-number {
    display: block;
    margin-top: 8px;
    font-size: 12px;
    color: var(--color-text-2);
    overflow-wrap: anywhere;
  }

  &__settings {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    color: var(--color-text);
    background: var(--color-recessed);
    border-radius: 50%;
  }

  &__settings-icon {
    font-size: 24px;
    color: var(--color-text);
  }

  &__summary {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 20px 12px;
    padding: 22px 20px 20px;
    margin: 0;
  }

  &__summary-item {
    display: flex;
    flex-direction: column;
    gap: 6px;
    min-width: 0;
    margin: 0;
  }

  &__summary-item + &__summary-item {
    border: 0;
  }

  &__summary-label {
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);
  }

  &__summary-value {
    margin: 0;
    font-size: 19px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.3;
    overflow-wrap: anywhere;
  }

  &__quick-actions {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    padding: 14px 6px;
    border-top: 1px solid var(--color-edge);
  }

  &__quick-action {
    display: grid;
    grid-template-rows: 52px minmax(34px, auto);
    gap: 6px;
    place-items: center;
    min-width: 0;
    padding: 0 4px;
    color: var(--color-text);
    text-decoration: none;
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: var(--radius-card);
  }

  &__quick-icon {
    display: grid;
    place-items: center;
    width: 40px;
    height: 36px;
    font-size: 22px;
    color: var(--color-text);
  }

  &__quick-label {
    align-self: start;
    max-width: 100%;
    font-size: 13px;
    line-height: 17px;
    text-align: center;
    overflow-wrap: anywhere;
  }

  &__menu {
    display: grid;
  }

  &__menu-item {
    display: flex;
    gap: 14px;
    align-items: center;
    width: 100%;
    min-height: 60px;
    padding: 14px 0;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: transparent;
    border: 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &__menu-item + &__menu-item {
    border-top: 1px solid var(--color-border);
  }

  &__menu-icon {
    font-size: 22px;
    color: var(--color-text-2);
  }

  &__menu-label {
    min-width: 0;
    font-size: 15px;
    line-height: 20px;
    overflow-wrap: anywhere;
  }

  &__menu-arrow {
    justify-self: end;
    font-size: 18px;
    color: var(--color-text-2);
  }

  &__tiers {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    padding: 18px 0;
    border-block: 1px solid var(--color-edge);
  }

  &__tier {
    display: flex;
    flex-direction: column;
    gap: 8px;
    align-items: center;
    justify-content: center;
    min-height: 64px;
    padding: 8px;
    color: var(--color-text);
    text-decoration: none;
  }

  &__tier-icon {
    width: 44px;
    height: 44px;
    object-fit: contain;
  }

  &__tier-label {
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    font-weight: 600;
    line-height: 20px;
    color: inherit;
    white-space: nowrap;
  }

  &__logout {
    min-height: 48px;
    padding: 12px;
    font-size: 14px;
    color: var(--color-danger);
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__settings:focus-visible,
  &__quick-action:focus-visible,
  &__menu-item:focus-visible,
  &__tier:focus-visible,
  &__logout:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: -2px;
  }

  &__settings:active,
  &__quick-action:active,
  &__menu-item:active,
  &__tier:active,
  &__logout:active {
    opacity: 0.78;
  }
}

.my-page__coming-soon {
  font-size: 12px;
  color: var(--color-text-2);
}

.my-page__identity {
  min-width: 0;
}

.my-page__name {
  font-size: 25px;
  font-weight: 550;
  line-height: 1.3;
  overflow-wrap: anywhere;
}

.my-page__menu-arrow {
  margin-left: auto;
}

.my-page__overview {
  overflow: hidden;
  background: var(--color-surface);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-panel);
}

.my-page__summary-item:first-child {
  grid-column: 1 / -1;
}

.my-page__summary-item:first-child .my-page__summary-value {
  font-size: 36px;
  letter-spacing: -0.03em;
}

.my-page__section-title {
  margin: 10px 0 -8px;
  font-size: 19px;
  font-weight: 550;
}

.my-page__tier--gold {
  color: var(--tier-gold);
}

.my-page__tier--platinum {
  color: var(--tier-platinum);
}

.my-page__tier--diamond {
  color: var(--tier-diamond);
}
</style>
