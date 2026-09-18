<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import actionBalanceImage from '#/assets/images/my/action-balance.png';
import actionBankImage from '#/assets/images/my/action-bank.png';
import actionDepositImage from '#/assets/images/my/action-deposit.png';
import actionWithdrawImage from '#/assets/images/my/action-withdraw.png';
import profileBackdropImage from '#/assets/images/my/profile-backdrop.png';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';
import LedgerRecords from '#/views/fund/ledger/records.vue';

/** 资金页面的业务入口配置。 */
interface FundAction {
  /** 入口的 Vant 图标名称。 */
  icon: string;
  /** 入口显示文本的本地化消息键。 */
  label: string;
  /** 目标业务页面的路由地址。 */
  to: string;
}

const { locale, t } = useI18n();
const auth = useAuthStore();
const refreshing = ref(false);

const accountSummary = computed(() => [
  {
    amount: formatMoney(auth.userInfo?.balance ?? '0.00'),
    label: 'fund.balance',
  },
  {
    amount: formatMoney(auth.userInfo?.depositTotal ?? '0.00'),
    label: 'fund.depositTotal',
  },
  {
    amount: formatMoney(auth.userInfo?.withdrawTotal ?? '0.00'),
    label: 'fund.withdrawalTotal',
  },
]);
onMounted(() => {
  if (auth.authenticated) {
    void auth.getUserInfo().catch(() => {
      showToast({ message: t('request.networkError'), type: 'fail' });
    });
  }
});

function formatMoney(value: string) {
  return formatNairaString(value, locale.value);
}
function summaryValueClasses(formattedAmount: string) {
  return {
    'fund-page__summary-value--compact': formattedAmount.length >= 11,
    'fund-page__summary-value--condensed': formattedAmount.length >= 15,
  };
}
async function refresh() {
  refreshing.value = true;
  try {
    await auth.getUserInfo();
  } catch {
    showToast({ message: t('request.networkError'), type: 'fail' });
  } finally {
    refreshing.value = false;
  }
}

const fundActions: FundAction[] = [
  {
    icon: actionDepositImage,
    label: 'fund.deposit',
    to: '/fund/deposit',
  },
  {
    icon: actionWithdrawImage,
    label: 'fund.withdraw',
    to: '/fund/withdraw',
  },
  {
    icon: actionBankImage,
    label: 'fund.bank',
    to: '/my/bank-account',
  },
  {
    icon: actionBalanceImage,
    label: 'fund.balanceDetails',
    to: '/fund/ledger',
  },
];
</script>

<template>
  <main class="mobile-page fund-page">
    <NavBar locale :title="t('fund.title')" />

    <van-pull-refresh v-model="refreshing" @refresh="refresh">
      <div class="mobile-page__content fund-page__content">
        <section
          class="fund-page__account"
          :aria-label="t('fund.accountSummary')"
          :style="{ backgroundImage: `url(${profileBackdropImage})` }"
        >
          <header class="fund-page__account-header">
            <span class="fund-page__avatar" aria-hidden="true">N</span>
            <div class="fund-page__account-identity">
              <span class="fund-page__account-label">{{
                t('fund.account')
              }}</span>
              <strong class="fund-page__account-number">
                {{
                  auth.userInfo
                    ? `+${auth.userInfo.dialCode} ${auth.userInfo.phone}`
                    : '-'
                }}
              </strong>
            </div>
            <span class="fund-page__currency-code">NGN</span>
          </header>

          <dl class="fund-page__summary">
            <div
              v-for="item in accountSummary"
              :key="item.label"
              class="fund-page__summary-item"
            >
              <dt class="fund-page__summary-label">{{ t(item.label) }}</dt>
              <dd
                class="fund-page__summary-value"
                :class="summaryValueClasses(item.amount)"
              >
                <span>{{ item.amount }}</span>
              </dd>
            </div>
          </dl>
        </section>

        <nav class="fund-page__actions" :aria-label="t('fund.quickActions')">
          <RouterLink
            v-for="action in fundActions"
            :key="action.label"
            class="fund-page__action"
            :to="action.to"
          >
            <img class="fund-page__action-icon" :src="action.icon" alt="" />
            <span class="fund-page__action-label">{{ t(action.label) }}</span>
          </RouterLink>
        </nav>
      </div>
    </van-pull-refresh>

    <section class="fund-page__history" :aria-label="t('fund.records')">
      <header class="fund-page__history-header">
        <h1 class="fund-page__history-title">{{ t('fund.records') }}</h1>
        <van-icon name="records-o" aria-hidden="true" />
      </header>
      <LedgerRecords embedded />
    </section>
  </main>
</template>

<style scoped lang="scss">
.fund-page {
  min-height: calc(
    100dvh - var(--mobile-tabbar-height) - env(safe-area-inset-bottom)
  );
  overflow-x: clip;

  &__content {
    display: grid;
    gap: 12px;
    padding: 16px 12px 12px;
  }

  &__account {
    padding: 18px 16px 14px;
    overflow: hidden;
    color: #fff;
    background-color: rgb(13 15 53 / 26%);
    background-position: center;
    background-size: cover;
    border: 1px solid rgb(255 255 255 / 14%);
    border-radius: 8px;
    background-blend-mode: multiply;
  }

  &__account-header {
    display: grid;
    grid-template-columns: 48px minmax(0, 1fr) auto;
    gap: 12px;
    align-items: center;
  }

  &__avatar {
    display: grid;
    place-items: center;
    width: 48px;
    height: 48px;
    font-size: 21px;
    font-weight: 750;
    background: #151b32;
    border: 2px solid rgb(255 255 255 / 78%);
    border-radius: 50%;
    box-shadow: 0 8px 18px rgb(13 15 53 / 26%);
  }

  &__account-identity {
    display: grid;
    gap: 2px;
    min-width: 0;
  }

  &__account-label {
    font-size: 12px;
    line-height: 17px;
    color: rgb(255 255 255 / 68%);
  }

  &__account-number {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 17px;
    font-weight: 650;
    line-height: 22px;
    white-space: nowrap;
  }

  &__currency-code {
    padding: 5px 9px;
    font-size: 11px;
    font-weight: 700;
    line-height: 14px;
    background: rgb(13 15 53 / 24%);
    border: 1px solid rgb(255 255 255 / 20%);
    border-radius: 6px;
  }

  &__summary {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    padding-top: 16px;
    margin: 16px 0 0;
    border-top: 1px solid rgb(255 255 255 / 16%);
  }

  &__summary-item {
    min-width: 0;
    margin: 0;
    text-align: center;
  }

  &__summary-item + &__summary-item {
    border-left: 1px solid rgb(255 255 255 / 16%);
  }

  &__summary-label {
    min-height: 34px;
    padding: 0 10px;
    font-size: 12px;
    line-height: 17px;
    color: rgb(255 255 255 / 68%);
  }

  &__summary-value {
    display: flex;
    gap: 2px;
    align-items: baseline;
    justify-content: center;
    margin: 5px 0 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 17px;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    line-height: 22px;
    white-space: nowrap;
  }

  &__summary-value--compact {
    font-size: 12px;
  }

  &__summary-value--condensed {
    font-size: 10px;
  }

  &__summary-currency {
    font-size: 12px;
    color: #f9d9aa;
  }

  &__actions {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    min-height: 104px;
    padding: 13px 8px 10px;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__action {
    display: grid;
    grid-template-rows: 48px minmax(32px, auto);
    gap: 5px;
    place-items: center;
    min-width: 0;
    padding: 0 4px;
    color: var(--color-text);
    text-decoration: none;
    border-radius: 6px;
  }

  &__action-icon {
    display: block;
    width: 46px;
    height: 46px;
    object-fit: contain;
  }

  &__action-label {
    align-self: start;
    max-width: 100%;
    font-size: 13px;
    line-height: 17px;
    text-align: center;
    overflow-wrap: anywhere;
  }

  &__action:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: -2px;
  }

  &__action:active {
    opacity: 0.78;
  }

  &__history {
    border-top: 1px solid var(--color-border);
  }

  &__history-header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    padding: 16px 16px 10px;
  }

  &__history-header > .van-icon {
    font-size: 20px;
    color: var(--color-text-2);
  }

  &__history-title {
    margin: 0;
    font-size: 17px;
    font-weight: 700;
    line-height: 22px;
  }
}

@media (max-width: 359px) {
  .fund-page {
    &__content {
      padding-right: 10px;
      padding-left: 10px;
    }

    &__account {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__account-header {
      grid-template-columns: 44px minmax(0, 1fr) auto;
      gap: 9px;
    }

    &__avatar {
      width: 44px;
      height: 44px;
    }

    &__account-number {
      font-size: 16px;
    }

    &__summary-label {
      padding-right: 5px;
      padding-left: 5px;
    }

    &__summary-value {
      font-size: 15px;
    }

    &__summary-value--compact {
      font-size: 11px;
    }

    &__summary-value--condensed {
      font-size: 10px;
      letter-spacing: -0.2px;
    }

    &__action-label {
      font-size: 12px;
    }
  }
}
</style>
