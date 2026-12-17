<script setup lang="ts">
import type { CashBonusApi } from '#/api/core/cash-bonus';

import { computed, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import NavBar from '#/components/nav-bar/index.vue';

import BonusFeedback from './components/bonus-feedback.vue';
import BonusHero from './components/bonus-hero.vue';
import BonusProgress from './components/bonus-progress.vue';
import BonusRules from './components/bonus-rules.vue';
import BonusTasks from './components/bonus-tasks.vue';
import { formatCashBonus } from './presentation';
import { useCashBonus, useCashBonusSignIn } from './use-cash-bonus';

import './cash-bonus.css';

const { t, locale } = useI18n();
const bonus = useCashBonus();
const signIn = useCashBonusSignIn();
const rulesOpen = ref(false);
const receipt = computed(() =>
  bonus.progress?.status === 'PAID' ? bonus.progress : undefined,
);
const tasks = computed(() => {
  const progress = bonus.progress;
  return progress?.enabled &&
    progress.status !== 'NEW' &&
    progress.status !== 'PAID'
    ? progress
    : undefined;
});
const amount = computed(() => {
  const value = receipt.value?.paidAmount ?? bonus.activity?.rewardAmount;
  return value === undefined ? '' : formatCashBonus(value, locale.value);
});
const displayLoadFailure = computed(
  () =>
    bonus.loadFailed &&
    bonus.feedback !== 'VERIFY_CLAIM' &&
    bonus.feedback !== 'CHANGED',
);
const taskOrder = {
  FINAL: 3,
  INVITE: 2,
  READY: 4,
  VIP: 1,
} as const satisfies Record<CashBonusApi.Tasks['status'], number>;

watch(
  () => tasks.value?.status,
  (next, previous) => {
    if (previous && next && taskOrder[next] > taskOrder[previous]) {
      showToast({
        message: t('cashBonus.step.title'),
        type: 'success',
      });
    }
  },
);

function start() {
  return bonus.session === null ? signIn() : bonus.joinBonus();
}
</script>

<template>
  <main class="mobile-page cash-bonus-page">
    <NavBar left-arrow left-arrow-fallback="/" :title="t('cashBonus.title')">
      <template #right>
        <button
          v-if="bonus.activity?.enabled && !receipt"
          class="cash-bonus-text-button"
          type="button"
          @click="rulesOpen = true"
        >
          {{ t('cashBonus.rules.short') }}
        </button>
      </template>
    </NavBar>
    <div class="cash-bonus-page__content">
      <van-loading v-if="!bonus.activity && !bonus.loadFailed" vertical>
        {{ t('cashBonus.loading') }}
      </van-loading>
      <section v-if="displayLoadFailure" class="cash-bonus-card" role="status">
        <h2>{{ t('cashBonus.loadFailed.title') }}</h2>
        <p>{{ t('cashBonus.loadFailed.help') }}</p>
        <van-button
          block
          type="primary"
          :loading="bonus.loading"
          @click="bonus.refresh"
        >
          {{ t('cashBonus.retry') }}
        </van-button>
      </section>

      <template v-if="receipt">
        <BonusHero
          :amount="amount"
          :label="t('cashBonus.receipt.title')"
          heading
        >
          <span>{{ t('cashBonus.receipt.balance') }}</span>
          <BonusProgress
            :label="t('cashBonus.progress')"
            :value="receipt.progress"
            show-value
          />
        </BonusHero>
        <section class="cash-bonus-card">
          <h2>{{ t('cashBonus.receipt.heading') }}</h2>
          <dl class="cash-bonus-page__receipt">
            <div>
              <dt>{{ t('cashBonus.receipt.amount') }}</dt>
              <dd>{{ amount }}</dd>
            </div>
            <div>
              <dt>{{ t('cashBonus.receipt.time') }}</dt>
              <dd>
                <time :datetime="receipt.paidAt">{{
                  formatDateTime(receipt.paidAt)
                }}</time>
              </dd>
            </div>
            <div>
              <dt>{{ t('cashBonus.receipt.reference') }}</dt>
              <dd>{{ receipt.ledgerId }}</dd>
            </div>
          </dl>
          <van-button
            block
            type="primary"
            :to="{ name: 'ledger', query: { type: 'CASH_BONUS' } }"
          >
            {{ t('cashBonus.receipt.ledger') }}
          </van-button>
        </section>
      </template>

      <section
        v-else-if="bonus.activity && !bonus.activity.enabled"
        class="cash-bonus-card"
      >
        <h2>{{ t('cashBonus.closed.title') }}</h2>
        <p>{{ t('cashBonus.closed.help') }}</p>
        <van-button block type="primary" :to="{ name: 'home' }">
          {{ t('cashBonus.closed.home') }}
        </van-button>
      </section>

      <template v-else-if="bonus.activity?.enabled">
        <BonusHero
          :amount="amount"
          :label="
            t(
              tasks?.status === 'READY'
                ? 'cashBonus.ready.title'
                : 'cashBonus.title',
            )
          "
          :layout="!tasks || tasks.status === 'READY' ? 'centered' : 'wide'"
          heading
        >
          <template v-if="tasks">
            <BonusProgress
              :animate="bonus.progressIntro"
              :label="
                t(
                  tasks.status === 'READY'
                    ? 'cashBonus.ready.done'
                    : 'cashBonus.progress',
                )
              "
              :value="tasks.progress"
              show-value
              @intro="bonus.progressIntro = false"
            />
            <van-button
              v-if="tasks.status === 'READY'"
              block
              class="cash-bonus-gold-button"
              :disabled="!bonus.canAct"
              :loading="bonus.action === 'claim'"
              :loading-text="t('cashBonus.claim.pending')"
              @click="bonus.claim"
            >
              {{ t('cashBonus.claim.submit') }}
            </van-button>
          </template>
          <template v-else>
            <span>{{ t('cashBonus.intro') }}</span>
            <span v-if="bonus.feedback === 'JOIN_FAILED'" role="alert">
              {{ t('cashBonus.joinFailed') }}
            </span>
            <van-button
              block
              class="cash-bonus-gold-button"
              :disabled="!bonus.canAct"
              :loading="bonus.action === 'join'"
              @click="start"
            >
              {{ t('cashBonus.start') }}
            </van-button>
            <button
              class="cash-bonus-text-button cash-bonus-page__hero-rules"
              type="button"
              @click="rulesOpen = true"
            >
              {{ t('cashBonus.rules.open') }}
            </button>
          </template>
        </BonusHero>
        <BonusTasks v-if="tasks" :amount="amount" :progress="tasks" />
      </template>

      <BonusFeedback :amount="amount" />
      <BonusRules v-model="rulesOpen" />
    </div>
  </main>
</template>

<style scoped lang="scss">
.cash-bonus-page {
  &__content > .van-loading {
    justify-self: center;
    padding: 40px 16px;
  }

  &__hero-rules {
    color: #cde7e8;
  }

  &__receipt {
    display: grid;
    gap: 14px;
    margin: 18px 0;
    font-size: 14px;
  }

  &__receipt div {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.25fr);
    gap: 12px;
  }

  &__receipt dt {
    color: var(--color-text-2);
  }

  &__receipt dd {
    margin: 0;
    font-weight: 650;
    font-variant-numeric: tabular-nums;
    text-align: end;
    overflow-wrap: anywhere;
  }
}
</style>
