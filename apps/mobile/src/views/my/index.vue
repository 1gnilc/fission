<script setup lang="ts">
import type { ReferralTier } from '#/views/team/referral-tier/model';

import { computed, onMounted } from 'vue';
import { useI18n } from 'vue-i18n';

import actionBalanceImage from '#/assets/images/my/action-balance.png';
import actionBankImage from '#/assets/images/my/action-bank.png';
import actionDepositImage from '#/assets/images/my/action-deposit.png';
import actionWithdrawImage from '#/assets/images/my/action-withdraw.png';
import menuCompanyImage from '#/assets/images/my/menu-company.jpg';
import menuInviteImage from '#/assets/images/my/menu-invite.webp';
import menuLotteryImage from '#/assets/images/my/menu-lottery.png';
import menuMessageImage from '#/assets/images/my/menu-message.jpg';
import menuPasswordImage from '#/assets/images/my/menu-password.png';
import profileBackdropImage from '#/assets/images/my/profile-backdrop.png';
import supportImage from '#/assets/images/my/support.png';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import {
  REFERRAL_TIER_ICONS,
  REFERRAL_TIERS,
} from '#/views/team/referral-tier/model';

/** 我的页面快捷业务入口。 */
interface QuickAction {
  /** 入口图标名称。 */
  icon: string;
  /** 入口显示文本的本地化消息键。 */
  label: string;
  /** 可选目标地址；没有配置时由入口自身处理交互。 */
  to?: string;
}

const { t } = useI18n();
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
    icon: actionDepositImage,
    label: 'my.deposit',
    to: '/fund/deposit',
  },
  {
    icon: actionWithdrawImage,
    label: 'my.withdraw',
    to: '/fund/withdraw',
  },
  {
    icon: actionBankImage,
    label: 'my.bank',
    to: '/my/bank-account',
  },
  {
    icon: actionBalanceImage,
    label: 'my.balanceDetails',
    to: '/fund/ledger',
  },
];

const menuItems: QuickAction[] = [
  { icon: menuInviteImage, label: 'my.invite', to: '/invite' },
  { icon: menuLotteryImage, label: 'my.lottery' },
  { icon: menuPasswordImage, label: 'my.security', to: '/my/security' },
  { icon: menuMessageImage, label: 'my.messages' },
  {
    icon: menuCompanyImage,
    label: 'my.companyProfile',
    to: '/my/about-us',
  },
];

const tierItems: Record<ReferralTier, Pick<QuickAction, 'icon' | 'label'>> = {
  gold: {
    icon: REFERRAL_TIER_ICONS.gold,
    label: 'my.gold',
  },
  platinum: {
    icon: REFERRAL_TIER_ICONS.platinum,
    label: 'my.platinum',
  },
  diamond: {
    icon: REFERRAL_TIER_ICONS.diamond,
    label: 'my.diamond',
  },
};
const tiers = REFERRAL_TIERS.map((tier) => ({
  ...tierItems[tier],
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
</script>

<template>
  <main class="mobile-page my-page">
    <NavBar locale :title="t('my.title')" />

    <div class="mobile-page__content my-page__content">
      <section
        class="my-page__profile"
        :aria-label="t('my.account')"
        :style="{ backgroundImage: `url(${profileBackdropImage})` }"
      >
        <RouterLink
          class="my-page__avatar"
          :aria-label="t('setting.open')"
          to="/my/setting"
        >
          <img
            v-if="auth.userInfo?.avatarUrl"
            class="setting-page__avatar-image"
            :src="auth.userInfo?.avatarUrl"
          />
          <span v-else aria-hidden="true">N</span>
        </RouterLink>
        <strong class="my-page__account-number">{{
          auth.userInfo
            ? `+${auth.userInfo.dialCode} ${auth.userInfo.phone}`
            : '-'
        }}</strong>
        <RouterLink
          class="my-page__support"
          :aria-label="t('my.support')"
          to="/service"
        >
          <img class="my-page__support-icon" :src="supportImage" alt="" />
        </RouterLink>
      </section>

      <dl class="my-page__summary" :aria-label="t('my.accountSummary')">
        <div
          v-for="item in accountSummary"
          :key="item.label"
          class="my-page__summary-item"
        >
          <dt class="my-page__summary-label">{{ t(item.label) }}</dt>
          <dd class="my-page__summary-value">
            <span class="my-page__currency">₦</span>{{ item.amount }}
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
            <img class="my-page__quick-icon" :src="item.icon" alt="" />
            <span class="my-page__quick-label">{{ t(item.label) }}</span>
          </RouterLink>
          <button v-else class="my-page__quick-action" type="button">
            <img class="my-page__quick-icon" :src="item.icon" alt="" />
            <span class="my-page__quick-label">{{ t(item.label) }}</span>
          </button>
        </template>
      </section>

      <nav class="my-page__menu" :aria-label="t('my.services')">
        <template v-for="item in menuItems" :key="item.label">
          <RouterLink v-if="item.to" class="my-page__menu-item" :to="item.to">
            <img class="my-page__menu-icon" :src="item.icon" alt="" />
            <span class="my-page__menu-label">{{ t(item.label) }}</span>
            <van-icon
              class="my-page__menu-arrow"
              name="arrow"
              aria-hidden="true"
            />
          </RouterLink>
          <button v-else class="my-page__menu-item" type="button">
            <img class="my-page__menu-icon" :src="item.icon" alt="" />
            <span class="my-page__menu-label">{{ t(item.label) }}</span>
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
          :to="tier.to"
        >
          <img class="my-page__tier-icon" :src="tier.icon" alt="" />
          <span class="my-page__tier-label">{{ t(tier.label) }}</span>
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
    gap: 12px;
    padding: 16px 12px 24px;
  }

  &__profile {
    display: grid;
    grid-template-columns: 58px minmax(0, 1fr) 44px;
    gap: 14px;
    align-items: center;
    min-height: 116px;
    padding: 20px;
    color: #fff;
    background-color: rgb(13 15 53 / 32%);
    background-position: center;
    background-size: cover;
    border: 1px solid rgb(255 255 255 / 14%);
    border-radius: 8px;
    background-blend-mode: multiply;
  }

  &__avatar {
    display: grid;
    place-items: center;
    width: 58px;
    height: 58px;
    overflow: hidden;
    font-size: 25px;
    font-weight: 750;
    color: #fff;
    text-decoration: none;
    background: #151b32;
    border: 2px solid rgb(255 255 255 / 78%);
    border-radius: 50%;
    box-shadow: 0 8px 18px rgb(13 15 53 / 26%);

    &:focus-visible {
      outline: 2px solid var(--color-primary);
      outline-offset: 3px;
    }
  }

  &__account-number {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 19px;
    font-weight: 650;
    line-height: 1.35;
    white-space: nowrap;
  }

  &__support {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 8px;
    box-shadow: 0 8px 18px rgb(13 15 53 / 18%);
  }

  &__support-icon {
    display: block;
    width: 44px;
    height: 44px;
    object-fit: cover;
    border-radius: 8px;
  }

  &__summary {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    min-height: 94px;
    padding: 17px 8px;
    margin: 0;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__summary-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    min-width: 0;
    padding: 0 8px;
    margin: 0;
    text-align: center;
  }

  &__summary-item + &__summary-item {
    border-left: 1px solid var(--color-border);
  }

  &__summary-label {
    min-height: 32px;
    font-size: 12px;
    line-height: 16px;
    color: var(--color-text-2);
  }

  &__summary-value {
    margin: 5px 0 0;
    font-size: 17px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    line-height: 1.2;
    color: var(--color-text);
  }

  &__currency {
    margin-right: 2px;
    font-size: 12px;
    color: var(--color-warning);
  }

  &__quick-actions {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    min-height: 112px;
    padding: 14px 8px 12px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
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
    border-radius: 6px;
  }

  &__quick-icon {
    display: block;
    width: 48px;
    height: 48px;
    object-fit: contain;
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
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__menu-item {
    display: grid;
    grid-template-columns: 36px minmax(0, 1fr) 20px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 58px;
    padding: 9px 14px;
    color: var(--color-text);
    text-align: left;
    text-decoration: none;
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__menu-item + &__menu-item {
    border-top: 1px solid var(--color-border);
  }

  &__menu-icon {
    display: block;
    width: 36px;
    height: 36px;
    object-fit: cover;
    border-radius: 8px;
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
    min-height: 126px;
    padding: 14px 8px 12px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__tier {
    display: grid;
    grid-template-rows: 76px 22px;
    gap: 6px;
    place-items: center;
    min-width: 0;
    color: var(--color-text);
    text-decoration: none;
    border-radius: 6px;
  }

  &__tier-icon {
    display: block;
    width: 76px;
    height: 76px;
    object-fit: cover;
    border-radius: 8px;
  }

  &__tier-label {
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    font-weight: 600;
    line-height: 20px;
    color: var(--color-text);
    white-space: nowrap;
  }

  &__logout {
    width: 100%;
    min-height: 46px;
    padding: 10px 18px;
    font-size: 15px;
    font-weight: 600;
    line-height: 20px;
    color: var(--color-danger);
    cursor: pointer;
    background: color-mix(in srgb, var(--color-danger) 8%, transparent);
    border: 1px solid var(--color-danger);
    border-radius: 8px;
  }

  &__support:focus-visible,
  &__quick-action:focus-visible,
  &__menu-item:focus-visible,
  &__tier:focus-visible,
  &__logout:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: -2px;
  }

  &__support:active,
  &__quick-action:active,
  &__menu-item:active,
  &__tier:active,
  &__logout:active {
    opacity: 0.78;
  }
}

@media (max-width: 359px) {
  .my-page {
    &__content {
      padding-right: 10px;
      padding-left: 10px;
    }

    &__profile {
      grid-template-columns: 52px minmax(0, 1fr) 42px;
      gap: 10px;
      padding: 16px;
    }

    &__avatar {
      width: 52px;
      height: 52px;
    }

    &__account-number {
      font-size: 17px;
    }

    &__summary-item {
      padding-right: 4px;
      padding-left: 4px;
    }

    &__summary-value {
      font-size: 15px;
    }

    &__quick-label {
      font-size: 12px;
    }

    &__tier-icon {
      width: 66px;
      height: 66px;
    }

    &__tier {
      grid-template-rows: 66px 22px;
    }
  }
}
</style>
