<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import DeviceImage from '#/assets/images/market/device-vip-1.png';
import NavBar from '#/components/nav-bar/index.vue';

const { locale, t } = useI18n();
const deviceOrder = {
  deposit: 3000,
  earnings: 1350,
  endedAt: '2027-08-03',
  id: '26071517233613818',
  startedAt: '2026-07-15 17:23:36',
  vipLevel: 1,
};

function formatMoney(value: number) {
  return `₦${new Intl.NumberFormat(locale.value, {
    maximumFractionDigits: 0,
    minimumFractionDigits: 0,
  }).format(value)}`;
}
</script>

<template>
  <main class="mobile-page device-orders-page">
    <NavBar left-arrow :title="t('market.deviceOrders.title')" />

    <section
      class="device-orders-page__summary"
      :aria-label="t('market.deviceOrders.totalIncome')"
    >
      <div>
        <span class="device-orders-page__summary-label">
          {{ t('market.deviceOrders.totalIncome') }}
        </span>
        <strong class="device-orders-page__summary-value">
          {{ formatMoney(0) }}
        </strong>
      </div>
      <span class="device-orders-page__signal" aria-hidden="true">
        <i></i><i></i><i></i><i></i>
      </span>
    </section>

    <section class="device-orders-page__records">
      <article class="device-orders-page__order">
        <header class="device-orders-page__order-header">
          <div>
            <span class="device-orders-page__order-label">
              {{ t('market.deviceOrders.orderNumber') }}
            </span>
            <strong class="device-orders-page__order-number">
              {{ deviceOrder.id }}
            </strong>
          </div>
          <span class="device-orders-page__status">
            <span aria-hidden="true"></span>
            {{ t('market.deviceOrders.inProgress') }}
          </span>
        </header>

        <div class="device-orders-page__device">
          <figure class="device-orders-page__device-art">
            <img
              :src="DeviceImage"
              :alt="`${t('market.device')} ${deviceOrder.vipLevel}`"
            />
          </figure>
          <div class="device-orders-page__device-info">
            <span class="device-orders-page__device-index">NODE 01</span>
            <h1 class="device-orders-page__device-title">
              {{ t('market.device') }} {{ deviceOrder.vipLevel }}
            </h1>
            <dl class="device-orders-page__schedule">
              <div>
                <dt>{{ t('market.deviceOrders.startedAt') }}</dt>
                <dd>{{ deviceOrder.startedAt }}</dd>
              </div>
              <div>
                <dt>{{ t('market.deviceOrders.endsAt') }}</dt>
                <dd>{{ deviceOrder.endedAt }}</dd>
              </div>
            </dl>
          </div>
        </div>

        <dl class="device-orders-page__figures">
          <div>
            <dt>{{ t('market.deviceOrders.deposit') }}</dt>
            <dd>{{ formatMoney(deviceOrder.deposit) }}</dd>
          </div>
          <div>
            <dt>{{ t('market.deviceOrders.earnings') }}</dt>
            <dd>{{ formatMoney(deviceOrder.earnings) }}</dd>
          </div>
        </dl>
      </article>
    </section>
  </main>
</template>

<style scoped lang="scss">
.device-orders-page {
  min-height: 100dvh;
  padding-bottom: 20px;
  background: var(--color-canvas);

  &__summary {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 88px;
    padding: 14px 16px;
    margin: 12px;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 6px;

    &::before {
      position: absolute;
      top: 0;
      left: 0;
      width: 4px;
      height: 100%;
      content: '';
      background: var(--color-info);
    }
  }

  &__summary-label,
  &__summary-value {
    display: block;
  }

  &__summary-label {
    margin-bottom: 4px;
    font-size: 15px;
    line-height: 1.3;
    color: var(--color-text-2);
  }

  &__summary-value {
    font-size: 32px;
    font-weight: 800;
    line-height: 1.1;
    color: var(--color-info);
  }

  &__signal {
    display: flex;
    gap: 4px;
    align-items: end;
    height: 28px;

    i {
      display: block;
      width: 4px;
      background: var(--color-info);
      border-radius: 1px;
      opacity: 0.32;

      &:nth-child(1) {
        height: 7px;
      }

      &:nth-child(2) {
        height: 13px;
      }

      &:nth-child(3) {
        height: 20px;
      }

      &:nth-child(4) {
        height: 28px;
        opacity: 0.84;
      }
    }
  }

  &__records {
    padding: 0 12px;
  }

  &__order {
    position: relative;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 6px;

    &::after {
      position: absolute;
      right: 0;
      bottom: 0;
      width: 24px;
      height: 24px;
      pointer-events: none;
      content: '';
      border-right: 2px solid rgb(103 214 197 / 52%);
      border-bottom: 2px solid rgb(103 214 197 / 52%);
    }
  }

  &__order-header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    min-height: 60px;
    padding: 10px 13px;
    background: var(--color-nav);
    border-bottom: 1px solid rgb(103 214 197 / 14%);
  }

  &__order-label,
  &__order-number {
    display: block;
  }

  &__order-label {
    margin-bottom: 3px;
    font-size: 13px;
    line-height: 1.2;
    color: var(--color-text-2);
  }

  &__order-number {
    font-size: 16px;
    font-weight: 700;
    line-height: 1.25;
    overflow-wrap: anywhere;
  }

  &__status {
    display: flex;
    flex: 0 0 auto;
    gap: 7px;
    align-items: center;
    padding: 5px 8px;
    font-size: 13px;
    font-weight: 700;
    line-height: 1.2;
    color: var(--color-info);
    background: rgb(103 214 197 / 8%);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 4px;

    span {
      width: 6px;
      height: 6px;
      background: var(--color-info);
      border-radius: 50%;
      box-shadow: 0 0 0 3px rgb(103 214 197 / 10%);
    }
  }

  &__device {
    display: grid;
    grid-template-columns: 104px minmax(0, 1fr);
    gap: 12px;
    padding: 11px 13px;
  }

  &__device-art {
    display: grid;
    place-items: center;
    width: 104px;
    height: 104px;
    margin: 0;
    overflow: hidden;
    background: #070812;
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 4px;

    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  &__device-info {
    min-width: 0;
  }

  &__device-index {
    display: inline-block;
    margin-bottom: 3px;
    font-size: 13px;
    font-weight: 750;
    line-height: 1.2;
    color: var(--color-info);
  }

  &__device-title {
    margin: 0 0 7px;
    font-size: 24px;
    font-weight: 750;
    line-height: 1.2;
  }

  &__schedule {
    display: grid;
    gap: 5px;
    margin: 0;

    div {
      min-width: 0;
    }

    dt {
      margin-bottom: 1px;
      font-size: 13px;
      line-height: 1.2;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-size: 14px;
      font-weight: 650;
      line-height: 1.3;
      overflow-wrap: anywhere;
    }
  }

  &__figures {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    margin: 0;
    background: rgb(13 15 53 / 22%);
    border-top: 1px solid rgb(103 214 197 / 14%);

    div {
      min-width: 0;
      padding: 10px 13px;

      &:first-child {
        border-right: 1px solid rgb(103 214 197 / 14%);
      }
    }

    dt {
      margin-bottom: 3px;
      font-size: 13px;
      line-height: 1.2;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-size: 21px;
      font-weight: 800;
      line-height: 1.2;
      color: var(--color-info);
    }
  }
}

@media (max-width: 359px) {
  .device-orders-page {
    &__device {
      grid-template-columns: 92px minmax(0, 1fr);
      gap: 10px;
      padding: 10px 12px;
    }

    &__device-art {
      width: 92px;
      height: 92px;
    }

    &__order-header {
      padding-right: 12px;
      padding-left: 12px;
    }
  }
}
</style>
