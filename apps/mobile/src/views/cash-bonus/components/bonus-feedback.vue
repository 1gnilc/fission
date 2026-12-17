<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { useCashBonusStore } from '#/stores/cash-bonus';

import BonusDialog from './bonus-dialog.vue';

defineProps<{ amount: string }>();
const { t } = useI18n();
const bonus = useCashBonusStore();

const messages = {
  CHANGED: {
    action: 'cashBonus.changed.refresh',
    help: 'cashBonus.changed.help',
    icon: 'replay',
    title: 'cashBonus.changed.title',
  },
  CLAIM_FAILED: {
    action: 'cashBonus.retry',
    help: 'cashBonus.failed.help',
    icon: 'warning-o',
    title: 'cashBonus.failed.title',
  },
  INELIGIBLE: {
    action: 'cashBonus.ineligible.view',
    help: 'cashBonus.ineligible.help',
    icon: 'replay',
    title: 'cashBonus.ineligible.title',
  },
  SUCCESS: {
    action: 'cashBonus.receipt.view',
    help: 'cashBonus.receipt.balance',
    icon: 'success',
    title: 'cashBonus.receipt.success',
  },
  VERIFY_CLAIM: {
    action: 'cashBonus.unknown.check',
    help: 'cashBonus.unknown.help',
    icon: 'clock-o',
    title: 'cashBonus.unknown.title',
  },
} as const;
const feedback = computed(() => {
  const status = bonus.feedback;
  return status && status !== 'CLOSED' && status !== 'JOIN_FAILED'
    ? messages[status]
    : undefined;
});
const needsRead = computed(
  () => bonus.feedback === 'CHANGED' || bonus.feedback === 'VERIFY_CLAIM',
);
const dismissed = ref(false);
const shown = computed({
  get: () => Boolean(feedback.value) && !dismissed.value,
  set: (visible) => {
    if (visible) return;
    if (needsRead.value) dismissed.value = true;
    else bonus.dismissFeedback();
  },
});
const help = computed(() => {
  const current = bonus.progress;
  if (
    bonus.feedback === 'INELIGIBLE' &&
    current?.enabled &&
    current.status === 'INVITE'
  ) {
    return t('cashBonus.ineligible.count', {
      count: current.qualifiedFriendCount,
      target: current.inviteCount,
    });
  }
  return feedback.value ? t(feedback.value.help) : '';
});

watch(
  () => bonus.feedback,
  () => {
    dismissed.value = false;
  },
);

function acknowledge() {
  if (bonus.feedback === 'CHANGED') return bonus.reviewChanges();
  if (bonus.feedback === 'VERIFY_CLAIM') return bonus.refresh();
  if (bonus.feedback === 'CLAIM_FAILED') {
    return bonus.loadFailed ? bonus.refresh() : bonus.claim();
  }
  return bonus.dismissFeedback();
}
</script>

<template>
  <template v-if="feedback">
    <BonusDialog v-model="shown" :label="t(feedback.title)">
      <section class="cash-bonus-card cash-bonus-feedback">
        <span
          class="cash-bonus-feedback__icon"
          :class="{
            'cash-bonus-feedback__icon--success': bonus.feedback === 'SUCCESS',
          }"
          aria-hidden="true"
        >
          <van-icon :name="feedback.icon" />
        </span>
        <h2>{{ t(feedback.title) }}</h2>
        <strong
          v-if="bonus.feedback === 'SUCCESS'"
          class="cash-bonus-feedback__amount"
        >
          {{ amount }}
        </strong>
        <p>{{ help }}</p>
        <van-button
          block
          type="primary"
          :class="{ 'cash-bonus-gold-button': bonus.feedback === 'SUCCESS' }"
          :loading="bonus.loading"
          @click="acknowledge"
        >
          {{ t(feedback.action) }}
        </van-button>
      </section>
    </BonusDialog>
    <section
      v-if="dismissed && needsRead"
      class="cash-bonus-card"
      role="status"
    >
      <h2>{{ t(feedback.title) }}</h2>
      <p>{{ help }}</p>
      <van-button
        block
        type="primary"
        :loading="bonus.loading"
        @click="acknowledge"
      >
        {{ t(feedback.action) }}
      </van-button>
    </section>
  </template>
</template>

<style scoped lang="scss">
.cash-bonus-feedback {
  display: grid;
  gap: 16px;
  justify-items: center;
  padding: 25px 22px;
  text-align: center;

  &__icon {
    display: grid;
    place-items: center;
    width: 54px;
    height: 54px;
    font-size: 24px;
    color: var(--tier-gold);
    background: var(--color-surface-soft);
    border-radius: 100%;
  }

  &__icon--success {
    color: #17343a;
    background: #ffdfa2;
  }

  &__amount {
    max-width: 100%;
    font-size: clamp(1.65rem, 8vw, 2.5rem);
    font-weight: 800;
    color: var(--tier-gold);
    overflow-wrap: anywhere;
  }

  & p {
    margin: 0;
  }
}
</style>
