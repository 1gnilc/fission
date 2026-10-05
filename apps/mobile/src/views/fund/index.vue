<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import computeCore from '#/assets/images/compute-core.png';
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
      <h1 class="mobile-page__heading">
        {{ t('fund.title') }}
      </h1>
    </header>
    <van-pull-refresh v-model="refreshing" @refresh="refresh">
      <div class="mobile-page__content fund-page__content">
        <section
          class="fund-page__account"
          :aria-label="t('fund.accountSummary')"
        >
          <header class="fund-page__account-header">
            <span class="fund-page__avatar" aria-hidden="true">
              {{ auth.userInfo?.nickname.slice(0, 1) || 'QI' }}
            </span>
            <div class="fund-page__account-identity">
              <span class="fund-page__account-label">
                {{ t('fund.account') }}
              </span>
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
              <dt class="fund-page__summary-label">
                {{ t(item.label) }}
              </dt>
              <dd
                class="fund-page__summary-value"
                :class="summaryValueClasses(item.amount)"
              >
                <span>
                  {{ item.amount }}
                </span>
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
                'fund-page__action--utility': index > 1,
              }"
              :to="action.to"
            >
              <van-icon
                class="fund-page__action-icon"
                :name="action.icon"
                aria-hidden="true"
              />
              <span class="fund-page__action-label">
                {{ t(action.label) }}
              </span>
            </RouterLink>
          </nav>
        </section>
        <RouterLink
          class="fund-page__wallet"
          to="/fund/compute-wallet"
          :aria-label="t('computeWallet.openWallet')"
        >
          <div class="fund-page__wallet-content">
            <h2>
              {{ t('computeWallet.name') }}
            </h2>
            <span class="fund-page__wallet-label">
              {{ t('computeWallet.balance') }}
            </span>
            <strong>
              {{ formatMoney(auth.userInfo?.computeWalletBalance ?? '0.00') }}
            </strong>
            <span class="fund-page__wallet-cta">
              {{ t('computeWallet.openWallet') }}
              <van-icon name="arrow" aria-hidden="true" />
            </span>
          </div>
          <img
            class="fund-page__wallet-art"
            :src="computeCore"
            alt=""
            width="600"
            height="600"
            aria-hidden="true"
          />
        </RouterLink>
      </div>
    </van-pull-refresh>
    <section class="fund-page__history" :aria-label="t('fund.records')">
      <header class="fund-page__history-header">
        <h2 class="fund-page__history-title">
          {{ t('fund.records') }}
        </h2>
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
    padding: 16px 20px;
    color: var(--color-text);
    background: var(--color-recessed);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);
  }

  &__account-header {
    display: flex;
    gap: 10px;
    align-items: center;
  }

  &__avatar {
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 32px;
    height: 32px;
    font-size: 14px;
    color: var(--color-text);
    background: var(--color-surface-soft);
    border-radius: var(--radius-button);
  }

  &__account-identity {
    display: grid;
    gap: 2px;
    min-width: 0;
    line-height: 1.3;
  }

  &__account-label {
    font-size: 12px;
    font-weight: 500;
    color: var(--color-text-2);
  }

  &__account-number {
    display: block;
    font-size: 12px;
    font-weight: 500;
    color: var(--color-text);
  }

  &__currency-code {
    font-size: 11px;
    font-weight: 500;
    color: var(--color-text-2);
    letter-spacing: 0.06em;
  }

  &__summary {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px 16px;
    margin: 12px 0 10px;
  }

  &__summary-item {
    min-width: 0;
    margin: 0;
    text-align: left;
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
    margin: 2px 0 0;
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

  &__wallet {
    position: relative;
    display: block;
    min-height: 168px;
    padding: 20px;
    margin-top: 16px;
    overflow: hidden;
    color: var(--color-text);
    text-decoration: none;
    background:
      radial-gradient(
        ellipse at 95% 0%,
        color-mix(in srgb, var(--color-primary) 16%, transparent),
        transparent 70%
      ),
      var(--color-canvas);
    border: 1px solid
      color-mix(in srgb, var(--color-primary) 40%, var(--color-border));
    border-radius: var(--radius-card);

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 3px;
    }

    &:active .fund-page__wallet-art {
      transform: translateY(-3px);
    }
  }

  &__wallet-content {
    position: relative;
    z-index: 1;
    width: calc(100% - 108px);

    h2 {
      margin: 0 0 12px;
      font-size: 20px;
      font-weight: 600;
      line-height: 1.25;
      letter-spacing: -0.02em;
    }

    strong {
      display: block;
      margin-top: 5px;
      font-size: 22px;
      font-weight: 500;
      font-variant-numeric: tabular-nums;
      line-height: 1.3;
      overflow-wrap: anywhere;
    }
  }

  &__wallet-label {
    display: block;
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);
  }

  &__wallet-cta {
    display: inline-flex;
    gap: 7px;
    align-items: center;
    min-height: 30px;
    margin-top: 10px;
    font-size: 13px;
    font-weight: 550;
    color: var(--color-primary);
  }

  &__wallet-art {
    position: absolute;
    top: 14px;
    right: -4px;
    width: 150px;
    height: 150px;
    pointer-events: none;
    transition: transform 220ms ease-out;
  }

  &__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 6px 8px;
    padding-top: 10px;
    border-top: 1px solid var(--color-edge);
  }

  &__action {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: center;
    min-width: 0;
    min-height: 46px;
    padding: 10px 8px;
    color: var(--color-text);
    text-decoration: none;
    border-radius: var(--radius-button);
    transition:
      background var(--motion-duration),
      opacity var(--motion-duration);
  }

  &__action-icon {
    flex: 0 0 auto;
    font-size: 20px;
  }

  &__action-label {
    font-size: 13px;
    font-weight: 500;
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
  padding-bottom: 0;
  margin-bottom: 0;
  text-align: left;
}

.fund-page__summary-item:first-child .fund-page__summary-value {
  font-size: clamp(30px, 8.8vw, 36px);
  font-weight: 500;
  letter-spacing: -0.025em;
  overflow-wrap: anywhere;
}

.fund-page__summary-item:first-child .fund-page__summary-value--compact {
  font-size: clamp(26px, 8vw, 34px);
}

.fund-page__summary-item:first-child .fund-page__summary-value--condensed {
  font-size: clamp(22px, 6.5vw, 28px);
}

.fund-page__action--utility {
  min-height: 44px;
  color: var(--color-text-2);
}

.fund-page__action--utility .fund-page__action-label {
  font-size: 12px;
}

.fund-page__action--utility .fund-page__action-icon {
  font-size: 18px;
  color: var(--color-primary);
}

.fund-page__action--utility:hover {
  background: var(--color-recessed);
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

@media (max-width: 359px) {
  .fund-page__account {
    padding: 14px 16px;
  }

  .fund-page__action {
    gap: 6px;
    padding: 10px 4px;
  }

  .fund-page__wallet {
    padding: 18px 16px;
  }

  .fund-page__wallet-content {
    width: calc(100% - 90px);
  }

  .fund-page__wallet-art {
    top: 26px;
    right: -10px;
    width: 112px;
    height: 112px;
  }
}
</style>
