<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import DeviceVip1 from '#/assets/images/market/device-vip-1.png';
import DeviceVip2 from '#/assets/images/market/device-vip-2.png';
import DeviceVip3 from '#/assets/images/market/device-vip-3.png';
import DeviceVip4 from '#/assets/images/market/device-vip-4.png';
import DeviceVip5 from '#/assets/images/market/device-vip-5.png';
import DeviceVip6 from '#/assets/images/market/device-vip-6.png';
import DeviceVip7 from '#/assets/images/market/device-vip-7.png';
import DeviceVip8 from '#/assets/images/market/device-vip-8.png';
import DeviceVip9 from '#/assets/images/market/device-vip-9.png';
import DeviceVip10 from '#/assets/images/market/device-vip-10.png';
import NavBar from '#/components/nav-bar/index.vue';

type PlanStatus = 'available' | 'ready' | 'working';

interface DevicePlan {
  balance: number;
  deposit: number;
  earningsTotal: number;
  earningsYesterday: number;
  id: number;
  image: string;
  term: number;
  vipLevel: number;
}

const { locale, t } = useI18n();
const showTransfer = ref(false);
const router = useRouter();
const selectedPlan = ref<DevicePlan>();
const transferAmount = ref(0);
const planStatus = reactive<Record<number, PlanStatus>>({});

const devicePlans: DevicePlan[] = [
  {
    balance: 0,
    deposit: 3000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 14,
    image: DeviceVip1,
    term: 365,
    vipLevel: 1,
  },
  {
    balance: 0,
    deposit: 10_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 15,
    image: DeviceVip2,
    term: 365,
    vipLevel: 2,
  },
  {
    balance: 0,
    deposit: 30_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 16,
    image: DeviceVip3,
    term: 365,
    vipLevel: 3,
  },
  {
    balance: 0,
    deposit: 90_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 17,
    image: DeviceVip4,
    term: 365,
    vipLevel: 4,
  },
  {
    balance: 0,
    deposit: 250_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 18,
    image: DeviceVip5,
    term: 365,
    vipLevel: 5,
  },
  {
    balance: 0,
    deposit: 800_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 19,
    image: DeviceVip6,
    term: 365,
    vipLevel: 6,
  },
  {
    balance: 0,
    deposit: 2_000_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 20,
    image: DeviceVip7,
    term: 365,
    vipLevel: 7,
  },
  {
    balance: 0,
    deposit: 3_000_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 21,
    image: DeviceVip8,
    term: 365,
    vipLevel: 8,
  },
  {
    balance: 0,
    deposit: 4_000_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 22,
    image: DeviceVip9,
    term: 365,
    vipLevel: 9,
  },
  {
    balance: 0,
    deposit: 5_000_000,
    earningsTotal: 0,
    earningsYesterday: 0,
    id: 23,
    image: DeviceVip10,
    term: 365,
    vipLevel: 10,
  },
];

function formatMoney(value: number) {
  const formattedValue = new Intl.NumberFormat(locale.value, {
    maximumFractionDigits: 0,
    minimumFractionDigits: 0,
  }).format(value);

  return `₦${formattedValue}`;
}

function getPlanStatus(plan: DevicePlan): PlanStatus {
  return planStatus[plan.id] ?? 'available';
}

function getActionLabel(plan: DevicePlan) {
  const status = getPlanStatus(plan);
  if (status === 'ready') return t('market.startWork');
  if (status === 'working') return t('market.atWork');
  return t('market.joinNow');
}

function activatePlan(plan: DevicePlan) {
  const status = getPlanStatus(plan);
  if (status === 'working') return;

  if (status === 'available') {
    planStatus[plan.id] = 'ready';
    showToast({ message: t('market.joined'), type: 'success' });
    return;
  }

  planStatus[plan.id] = 'working';
  showToast({ message: t('market.started'), type: 'success' });
}

async function openDeviceFundActivity(plan: DevicePlan) {
  await router.push({
    name: 'market-device-fund-activity',
    query: { id: plan.id },
  });
}

async function openDeviceOrders() {
  await router.push({ name: 'market-device-orders' });
}

function openTransfer(plan: DevicePlan) {
  selectedPlan.value = plan;
  transferAmount.value = 0;
  showTransfer.value = true;
}

function confirmTransfer() {
  showToast({ message: t('market.insufficientBalance'), type: 'fail' });
}
</script>

<template>
  <main class="mobile-page market-page">
    <NavBar locale :title="t('market.title')">
      <template #right>
        <button
          class="market-page__orders-button"
          type="button"
          :aria-label="t('market.deviceOrders.title')"
          :title="t('market.deviceOrders.title')"
          @click="openDeviceOrders"
        >
          <van-icon name="orders-o" aria-hidden="true" />
        </button>
      </template>
    </NavBar>

    <section class="market-page__plans" :aria-label="t('market.title')">
      <article
        v-for="plan in devicePlans"
        :key="plan.id"
        class="market-page__plan"
      >
        <header class="market-page__device-header">
          <div class="market-page__device-identity">
            <span class="market-page__device-index">
              {{ String(plan.vipLevel).padStart(2, '0') }}
            </span>
            <h2 class="market-page__device-title">
              {{ t('market.device') }} {{ plan.vipLevel }}
            </h2>
          </div>
          <span class="market-page__term">
            <span class="market-page__status-light" aria-hidden="true"></span>
            {{ plan.term }} {{ t('market.days') }}
          </span>
        </header>

        <div class="market-page__device-main">
          <figure class="market-page__device-art">
            <img
              :src="plan.image"
              :alt="`${t('market.device')} ${plan.vipLevel}`"
              loading="lazy"
            />
          </figure>

          <div class="market-page__access">
            <p class="market-page__access-label">
              {{ t('market.trialAmount') }}
            </p>
            <strong class="market-page__price">
              {{ formatMoney(plan.deposit) }}
            </strong>
            <button
              class="market-page__activate"
              :class="{
                'market-page__activate--working':
                  getPlanStatus(plan) === 'working',
              }"
              type="button"
              :disabled="getPlanStatus(plan) === 'working'"
              @click="activatePlan(plan)"
            >
              <van-icon
                :name="
                  getPlanStatus(plan) === 'working'
                    ? 'checked'
                    : 'play-circle-o'
                "
                aria-hidden="true"
              />
              <span>{{ getActionLabel(plan) }}</span>
            </button>
          </div>
        </div>

        <dl class="market-page__stats">
          <div class="market-page__stat">
            <dt>{{ t('market.balance') }}</dt>
            <dd>{{ formatMoney(plan.balance) }}</dd>
          </div>
          <div class="market-page__stat">
            <dt>{{ t('market.yesterdayEarnings') }}</dt>
            <dd>{{ formatMoney(plan.earningsYesterday) }}</dd>
          </div>
          <div class="market-page__stat">
            <dt>{{ t('market.totalEarnings') }}</dt>
            <dd>{{ formatMoney(plan.earningsTotal) }}</dd>
          </div>
        </dl>

        <footer class="market-page__utilities">
          <button
            class="market-page__utility"
            type="button"
            @click="openDeviceFundActivity(plan)"
          >
            <van-icon name="balance-list-o" aria-hidden="true" />
            <span>{{ t('market.deviceFundActivity.title') }}</span>
          </button>
          <button
            class="market-page__utility"
            type="button"
            @click="openTransfer(plan)"
          >
            <van-icon name="exchange" aria-hidden="true" />
            <span>{{ t('market.transferOut') }}</span>
          </button>
        </footer>
      </article>
    </section>
  </main>

  <van-popup
    v-model:show="showTransfer"
    class="market-page__sheet"
    closeable
    position="bottom"
    round
    safe-area-inset-bottom
  >
    <section v-if="selectedPlan" class="market-page__sheet-content">
      <h2 class="market-page__sheet-title">
        {{ t('market.transferTitle') }}
      </h2>
      <div class="market-page__transfer-balance">
        <span>{{ t('market.availableBalance') }}</span>
        <strong>{{ formatMoney(selectedPlan.balance) }}</strong>
      </div>
      <label class="market-page__transfer-label" for="market-transfer-amount">
        {{ t('market.transferAmount') }}
      </label>
      <div class="market-page__amount-field">
        <span class="market-page__amount-currency" aria-hidden="true">₦</span>
        <input
          id="market-transfer-amount"
          v-model.number="transferAmount"
          class="market-page__amount-input"
          autocomplete="off"
          inputmode="numeric"
          name="transferAmount"
          :max="selectedPlan.balance"
          min="0"
          step="1"
          type="number"
        />
      </div>
      <div class="market-page__sheet-actions">
        <van-button block @click="showTransfer = false">
          {{ t('market.cancel') }}
        </van-button>
        <van-button block type="primary" @click="confirmTransfer">
          {{ t('market.confirm') }}
        </van-button>
      </div>
    </section>
  </van-popup>
</template>

<style scoped lang="scss">
.market-page {
  min-height: 100dvh;
  padding-bottom: 12px;
  background: var(--color-canvas);

  &__orders-button {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    margin-right: -12px;
    font-size: 23px;
    color: var(--color-primary);
    cursor: pointer;
    background: transparent;
    border: 0;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__plans {
    display: grid;
    gap: 12px;
    padding: 12px;
  }

  &__plan {
    position: relative;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(103 214 197 / 24%);
    border-radius: 6px;
    box-shadow: 0 12px 28px rgb(5 6 27 / 18%);

    &::after {
      position: absolute;
      right: 0;
      bottom: 0;
      width: 24px;
      height: 24px;
      pointer-events: none;
      content: '';
      border-right: 2px solid rgb(103 214 197 / 48%);
      border-bottom: 2px solid rgb(103 214 197 / 48%);
    }
  }

  &__device-header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    min-height: 48px;
    padding: 8px 12px;
    background: var(--color-nav);
    border-bottom: 1px solid rgb(103 214 197 / 16%);
  }

  &__device-identity {
    display: flex;
    gap: 10px;
    align-items: center;
    min-width: 0;
  }

  &__device-index {
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 30px;
    height: 30px;
    font-size: 13px;
    font-weight: 800;
    color: var(--color-info);
    background: rgb(103 214 197 / 10%);
    border: 1px solid rgb(103 214 197 / 38%);
    border-radius: 4px;
  }

  &__device-title {
    min-width: 0;
    margin: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 18px;
    font-weight: 750;
    line-height: 1.25;
    white-space: nowrap;
  }

  &__term {
    display: flex;
    flex: 0 0 auto;
    gap: 7px;
    align-items: center;
    padding: 5px 8px;
    font-size: 13px;
    font-weight: 650;
    line-height: 1.2;
    color: var(--color-text-2);
    background: rgb(103 214 197 / 7%);
    border: 1px solid rgb(103 214 197 / 18%);
    border-radius: 4px;
  }

  &__status-light {
    width: 6px;
    height: 6px;
    background: var(--color-info);
    border-radius: 50%;
    box-shadow: 0 0 0 3px rgb(103 214 197 / 12%);
  }

  &__device-main {
    display: grid;
    grid-template-columns: 108px minmax(0, 1fr);
    gap: 12px;
    align-items: center;
    padding: 12px;
  }

  &__device-art {
    display: grid;
    place-items: center;
    width: 108px;
    height: 108px;
    margin: 0;
    overflow: hidden;
    background: #070812;
    border: 1px solid rgb(103 214 197 / 24%);
    border-radius: 4px;

    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  &__access {
    min-width: 0;
  }

  &__access-label {
    margin: 0 0 3px;
    font-size: 14px;
    line-height: 1.25;
    color: var(--color-text-2);
  }

  &__price {
    display: block;
    margin-bottom: 10px;
    font-size: 28px;
    font-weight: 800;
    line-height: 1.15;
    color: var(--color-info);
    overflow-wrap: anywhere;
  }

  &__activate {
    display: flex;
    gap: 7px;
    align-items: center;
    justify-content: center;
    width: 100%;
    min-height: 40px;
    padding: 6px 10px;
    font-size: 16px;
    font-weight: 750;
    line-height: 1.2;
    color: var(--color-on-primary);
    cursor: pointer;
    background: var(--color-primary);
    border: 1px solid rgb(255 255 255 / 14%);
    border-radius: 4px;

    .van-icon {
      flex: 0 0 auto;
      font-size: 18px;
    }

    &--working {
      color: var(--color-on-status);
      cursor: default;
      background: var(--color-success);
      opacity: 1;
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__stats {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    margin: 0 12px;
    overflow: hidden;
    background: rgb(13 15 53 / 22%);
    border: 1px solid rgb(103 214 197 / 14%);
    border-radius: 4px;
  }

  &__stat {
    min-width: 0;
    padding: 8px;
    text-align: center;
    border-right: 1px solid rgb(103 214 197 / 12%);

    &:last-child {
      border-right: 0;
    }

    dt {
      min-height: 28px;
      margin: 0 0 3px;
      font-size: 13px;
      line-height: 1.3;
      color: var(--color-text-2);
      overflow-wrap: anywhere;
    }

    dd {
      margin: 0;
      font-size: 16px;
      font-weight: 750;
      line-height: 1.2;
      color: var(--color-text);
    }
  }

  &__utilities {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
    padding: 8px 12px 10px;
  }

  &__utility {
    display: flex;
    gap: 7px;
    align-items: center;
    justify-content: center;
    min-width: 0;
    min-height: 36px;
    padding: 5px 8px;
    font-size: 14px;
    font-weight: 650;
    line-height: 1.2;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 1px solid rgb(103 214 197 / 18%);
    border-radius: 4px;

    .van-icon {
      flex: 0 0 auto;
      font-size: 17px;
      color: var(--color-info);
    }

    span {
      min-width: 0;
      overflow-wrap: anywhere;
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__sheet {
    width: min(100%, var(--mobile-page-width));
    max-height: 82dvh;
    overflow-y: auto;
    background: var(--color-surface);
  }

  &__sheet-content {
    min-height: 280px;
    padding: 20px 16px 22px;
  }

  &__sheet-title {
    padding-right: 32px;
    margin: 0;
    font-size: 22px;
    font-weight: 700;
    line-height: 1.3;
  }

  &__transfer-balance {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 13px;
    margin-top: 18px;
    background: var(--color-nav);
    border-radius: var(--radius-field);

    span {
      font-size: 14px;
      color: var(--color-text-2);
    }

    strong {
      font-size: 22px;
      color: var(--color-warning);
    }
  }

  &__transfer-label {
    display: block;
    margin: 18px 0 8px;
    font-size: 14px;
    font-weight: 700;
  }

  &__amount-field {
    display: flex;
    align-items: center;
    min-height: 52px;
    padding: 0 14px;
    background: var(--color-field);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-field);

    &:focus-within {
      border-color: var(--color-focus);
      box-shadow: 0 0 0 2px
        color-mix(in srgb, var(--color-focus) 18%, transparent);
    }
  }

  &__amount-currency {
    flex: 0 0 auto;
    margin-right: 8px;
    font-size: 20px;
    font-weight: 750;
    color: var(--color-field-text);
  }

  &__amount-input {
    width: 100%;
    min-width: 0;
    padding: 10px 0;
    font: inherit;
    font-size: 18px;
    font-weight: 700;
    line-height: 1.4;
    color: var(--color-field-text);
    appearance: textfield;
    caret-color: var(--color-field-text);
    outline: 0;
    background: transparent;
    border: 0;

    &::-webkit-inner-spin-button,
    &::-webkit-outer-spin-button {
      margin: 0;
      appearance: none;
    }

    &::placeholder {
      color: var(--color-field-muted);
    }
  }

  &__sheet-actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
    margin-top: 22px;
  }
}

@media (max-width: 359px) {
  .market-page {
    &__device-main {
      grid-template-columns: 92px minmax(0, 1fr);
      gap: 8px;
    }

    &__device-art {
      width: 92px;
      height: 92px;
    }

    &__price {
      font-size: 26px;
      white-space: nowrap;
    }

    &__stat {
      padding: 8px 6px;

      dt {
        font-size: 13px;
      }
    }
  }
}

:global(:root.van-theme-light) {
  .market-page {
    &__transfer-balance {
      border-color: var(--color-border);
    }

    &__plan {
      border-color: var(--color-border);
      box-shadow: 0 8px 24px rgb(13 15 53 / 8%);
    }

    &__utility,
    &__stats,
    &__term {
      border-color: var(--color-border);
    }
  }
}
</style>
