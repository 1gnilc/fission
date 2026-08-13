<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

type FundActivityType = 'divide' | 'transfer' | 'transferOut';

interface FundActivity {
  amount: number;
  createdAt: string;
  deviceLevel: number;
  id: number;
  type: FundActivityType;
}

const activities: FundActivity[] = [
  {
    amount: -150,
    createdAt: '2026-07-29 09:59:45',
    deviceLevel: 1,
    id: 1,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-29 09:58:20',
    deviceLevel: 1,
    id: 2,
    type: 'divide',
  },
  {
    amount: -150,
    createdAt: '2026-07-29 09:57:57',
    deviceLevel: 1,
    id: 3,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-27 13:02:29',
    deviceLevel: 1,
    id: 4,
    type: 'divide',
  },
  {
    amount: -150,
    createdAt: '2026-07-25 10:56:15',
    deviceLevel: 1,
    id: 5,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-25 03:04:53',
    deviceLevel: 1,
    id: 6,
    type: 'divide',
  },
  {
    amount: -150,
    createdAt: '2026-07-23 07:25:28',
    deviceLevel: 1,
    id: 7,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-23 07:24:33',
    deviceLevel: 1,
    id: 8,
    type: 'divide',
  },
  {
    amount: -300,
    createdAt: '2026-07-21 16:53:10',
    deviceLevel: 1,
    id: 9,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-21 16:52:27',
    deviceLevel: 1,
    id: 10,
    type: 'divide',
  },
  {
    amount: 150,
    createdAt: '2026-07-18 08:13:21',
    deviceLevel: 1,
    id: 11,
    type: 'divide',
  },
  {
    amount: -150,
    createdAt: '2026-07-17 13:00:53',
    deviceLevel: 1,
    id: 12,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-17 12:53:31',
    deviceLevel: 1,
    id: 13,
    type: 'divide',
  },
  {
    amount: -150,
    createdAt: '2026-07-16 00:12:18',
    deviceLevel: 1,
    id: 14,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-16 00:06:45',
    deviceLevel: 1,
    id: 15,
    type: 'divide',
  },
  {
    amount: -150,
    createdAt: '2026-07-15 17:33:39',
    deviceLevel: 1,
    id: 16,
    type: 'transferOut',
  },
  {
    amount: 150,
    createdAt: '2026-07-15 17:24:52',
    deviceLevel: 1,
    id: 17,
    type: 'divide',
  },
  {
    amount: 3000,
    createdAt: '2026-07-15 17:23:36',
    deviceLevel: 1,
    id: 18,
    type: 'transfer',
  },
];

const { locale, t } = useI18n();

function formatAmount(amount: number) {
  const sign = amount >= 0 ? '+' : '−';
  const value = new Intl.NumberFormat(locale.value, {
    maximumFractionDigits: 2,
    minimumFractionDigits: 2,
  }).format(Math.abs(amount));
  return `${sign}₦${value}`;
}

function getActivityLabel(type: FundActivityType) {
  return t(`market.deviceFundActivity.${type}`);
}
</script>

<template>
  <main class="mobile-page device-fund-activity-page">
    <NavBar left-arrow :title="t('market.deviceFundActivity.title')" />

    <section
      class="device-fund-activity-page__timeline"
      :aria-label="t('market.deviceFundActivity.title')"
    >
      <article
        v-for="activity in activities"
        :key="activity.id"
        class="device-fund-activity-page__activity"
        :class="`device-fund-activity-page__activity--${activity.type}`"
      >
        <span
          class="device-fund-activity-page__marker"
          aria-hidden="true"
        ></span>
        <div class="device-fund-activity-page__activity-card">
          <header class="device-fund-activity-page__activity-header">
            <div>
              <span class="device-fund-activity-page__activity-type">
                {{ getActivityLabel(activity.type) }}
              </span>
              <time class="device-fund-activity-page__activity-time">
                {{ activity.createdAt }}
              </time>
            </div>
            <strong class="device-fund-activity-page__amount">
              {{ formatAmount(activity.amount) }}
            </strong>
          </header>
          <dl class="device-fund-activity-page__device">
            <dt>{{ t('market.device') }}</dt>
            <dd>{{ String(activity.deviceLevel).padStart(2, '0') }}</dd>
          </dl>
        </div>
      </article>
    </section>
  </main>
</template>

<style scoped lang="scss">
.device-fund-activity-page {
  min-height: 100dvh;
  padding-bottom: 20px;
  background: var(--color-canvas);

  &__timeline {
    position: relative;
    display: grid;
    gap: 8px;
    padding: 12px 12px 16px 30px;

    &::before {
      position: absolute;
      top: 12px;
      bottom: 16px;
      left: 17px;
      width: 1px;
      content: '';
      background: rgb(103 214 197 / 24%);
    }
  }

  &__activity {
    position: relative;

    &--transferOut {
      --activity-color: var(--color-danger);
    }

    &--divide {
      --activity-color: var(--color-info);
    }

    &--transfer {
      --activity-color: var(--color-warning);
    }
  }

  &__marker {
    position: absolute;
    top: 17px;
    left: -19px;
    z-index: 1;
    width: 9px;
    height: 9px;
    background: var(--activity-color);
    border: 2px solid var(--color-canvas);
    border-radius: 50%;
    box-shadow: 0 0 0 3px
      color-mix(in srgb, var(--activity-color) 18%, transparent);
  }

  &__activity-card {
    position: relative;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(255 255 255 / 9%);
    border-radius: 6px;

    &::before {
      position: absolute;
      top: 0;
      left: 0;
      width: 3px;
      height: 100%;
      content: '';
      background: var(--activity-color);
    }
  }

  &__activity-header {
    display: flex;
    gap: 10px;
    align-items: flex-start;
    justify-content: space-between;
    padding: 10px 12px 8px 14px;
  }

  &__activity-type,
  &__activity-time {
    display: block;
  }

  &__activity-type {
    margin-bottom: 3px;
    font-size: 16px;
    font-weight: 750;
    line-height: 1.25;
  }

  &__activity-time {
    font-size: 13px;
    line-height: 1.3;
    color: var(--color-text-2);
  }

  &__amount {
    flex: 0 0 auto;
    font-size: 20px;
    font-weight: 800;
    line-height: 1.25;
    color: var(--activity-color);
  }

  &__device {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 6px 12px 6px 14px;
    margin: 0;
    background: rgb(13 15 53 / 18%);
    border-top: 1px solid rgb(255 255 255 / 7%);

    dt {
      font-size: 13px;
      color: var(--color-text-2);
    }

    dd {
      display: grid;
      place-items: center;
      width: 30px;
      height: 23px;
      margin: 0;
      font-size: 13px;
      font-weight: 800;
      color: var(--color-info);
      background: rgb(103 214 197 / 8%);
      border: 1px solid rgb(103 214 197 / 18%);
      border-radius: 3px;
    }
  }
}

@media (max-width: 359px) {
  .device-fund-activity-page__activity-header {
    gap: 8px;
    padding-right: 11px;
  }
}
</style>
