<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';
import LedgerRecords from '#/views/fund/ledger/records.vue';

interface FundAction {
  icon: string;
  label: string;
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
    icon: 'down',
    label: 'fund.deposit',
    to: '/fund/deposit',
  },
  {
    icon: 'upgrade',
    label: 'fund.withdraw',
    to: '/fund/withdraw',
  },
  {
    icon: 'credit-pay',
    label: 'fund.bank',
    to: '/bank-account',
  },
  {
    icon: 'orders-o',
    label: 'fund.balanceDetails',
    to: '/fund/ledger',
  },
];
</script>

<template>
  <main class="mobile-page fund-page">
    <NavBar locale :title="t('fund.title')" />
    <header class="mobile-page__title-group">
      <h1 class="mobile-page__heading">{{ t('fund.title') }}</h1>
    </header>

    <van-pull-refresh v-model="refreshing" @refresh="refresh">
      <div class="mobile-page__content fund-page__content">
        <section
          class="fund-page__account"
          :aria-label="t('fund.accountSummary')"
        >
          <header class="fund-page__account-header">
            <span class="fund-page__avatar" aria-hidden="true">{{
              auth.userInfo?.nickname.slice(0, 1) || 'QI'
            }}</span>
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
          <nav class="fund-page__actions" :aria-label="t('fund.quickActions')">
            <RouterLink
              v-for="(action, index) in fundActions"
              :key="action.label"
              class="fund-page__action"
              :class="{
                'fund-page__action--primary': index === 0,
                'fund-page__action--secondary': index === 1,
              }"
              :to="action.to"
            >
              <van-icon
                class="fund-page__action-icon"
                :name="action.icon"
                aria-hidden="true"
              />
              <span class="fund-page__action-label">{{ t(action.label) }}</span>
            </RouterLink>
          </nav>
        </section>
      </div>
    </van-pull-refresh>

    <section class="fund-page__history" :aria-label="t('fund.records')">
      <header class="fund-page__history-header">
        <h2 class="fund-page__history-title">{{ t('fund.records') }}</h2>
        <RouterLink
          class="fund-page__history-link"
          to="/fund/ledger"
          :aria-label="t('fund.balanceDetails')"
        >
          <van-icon name="arrow" aria-hidden="true" />
        </RouterLink>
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
    padding: 16px var(--page-inset) 22px;
  }

  &__account {
    padding: 22px;
    color: var(--color-text);
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
  }

  &__account-header {
    display: flex;
    gap: 10px;
    align-items: center;
  }

  &__avatar {
    display: grid;
    place-items: center;
    width: 34px;
    height: 34px;
    font-size: 16px;
    color: var(--color-text);
    background: var(--color-surface-soft);
    border-radius: 50%;
  }

  &__account-identity {
    display: grid;
    gap: 2px;
    min-width: 0;
  }

  &__account-label {
    font-size: 13px;
    font-weight: 500;
    color: var(--color-text);
  }

  &__account-number {
    display: block;
    font-size: 12px;
    font-weight: 400;
    color: var(--color-text-2);
  }

  &__currency-code {
    padding: 5px 9px;
    font-size: 11px;
    font-weight: 700;
    line-height: 14px;
    background: color-mix(in srgb, var(--color-canvas) 24%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-text) 20%, transparent);
    border-radius: var(--radius-card);
  }

  &__summary {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 14px;
    margin: 26px 0 20px;
  }

  &__summary-item {
    min-width: 0;
    margin: 0;
    text-align: center;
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
    margin: 8px 0 0;
    font-size: 18px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.3;
    overflow-wrap: anywhere;
  }

  &__summary-value--compact {
    font-size: 16px;
  }

  &__summary-value--condensed {
    font-size: 14px;
  }

  &__summary-currency {
    font-size: 12px;
    color: var(--color-warning);
  }

  &__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px 10px;
    padding-top: 18px;
    border-top: 1px solid var(--color-edge);
  }

  &__action {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: center;
    min-width: 0;
    min-height: 44px;
    padding: 10px 6px;
    color: var(--color-text-2);
    text-decoration: none;
    border-radius: var(--radius-button);
  }

  &__action-icon {
    flex: 0 0 auto;
    font-size: 20px;
  }

  &__action-label {
    font-size: 13px;
    line-height: 1.4;
    text-align: center;
  }

  &__action:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: -2px;
  }

  &__action:active {
    opacity: 0.78;
  }

  &__history {
    padding: 0 var(--page-inset);
  }

  &__history-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 6px 0 12px;
  }

  &__history-link {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    margin-right: -10px;
    font-size: 18px;
    color: var(--color-text-2);
    border-radius: var(--radius-button);

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: -2px;
    }
  }

  &__history-title {
    margin: 0;
    font-size: 20px;
    font-weight: 550;
  }
}

.fund-page__summary-item:first-child {
  grid-column: 1 / -1;
  align-items: flex-start;
  padding-bottom: 20px;
  margin-bottom: 12px;
  text-align: left;
  border-bottom: 1px solid var(--color-border);
}

.fund-page__summary-item:first-child .fund-page__summary-value {
  font-size: clamp(30px, 10vw, 46px);
  font-weight: 500;
  letter-spacing: -0.025em;
  overflow-wrap: anywhere;
}

.fund-page__action--primary {
  color: var(--color-on-primary);
  background: var(--color-primary);
}

.fund-page__action--secondary {
  color: var(--color-text);
  background: var(--color-surface-soft);
}

.fund-page__currency-code {
  margin-left: auto;
}
</style>
