<script setup lang="ts">
import { computed, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { useHomeStore } from '#/stores';

import { formatCashBonus } from '../presentation';
import { useCashBonus, useCashBonusSignIn } from '../use-cash-bonus';
import BonusDialog from './bonus-dialog.vue';
import BonusHero from './bonus-hero.vue';
import BonusProgress from './bonus-progress.vue';
import BonusRules from './bonus-rules.vue';

import '../cash-bonus.css';

const props = defineProps<{
  announcementsDone: boolean;
}>();

const home = useHomeStore();
const bonus = useCashBonus();
const signIn = useCashBonusSignIn();
const router = useRouter();
const { locale, t } = useI18n();
const rulesOpen = ref(false);
const active = computed(() =>
  bonus.activity?.enabled ? bonus.activity : undefined,
);
const amount = computed(() =>
  active.value ? formatCashBonus(active.value.rewardAmount, locale.value) : '',
);
const status = computed(() => bonus.progress?.status ?? 'NEW');
const progress = computed(() => {
  const current = bonus.progress;
  return current && 'progress' in current ? current.progress : undefined;
});
const title = computed(() => {
  if (status.value === 'PAID') return t('cashBonus.receipt.title');
  if (status.value === 'READY') return t('cashBonus.ready.title');
  return t('cashBonus.title');
});
const actionLabel = computed(() => {
  if (status.value === 'PAID') return t('cashBonus.receipt.view');
  if (status.value === 'READY') return t('cashBonus.claim.submit');
  return status.value === 'NEW'
    ? t('cashBonus.start')
    : t('cashBonus.continue');
});
const actionDisabled = computed(
  () => !bonus.canAct && (status.value === 'NEW' || status.value === 'READY'),
);
const promotionOwner = computed(() =>
  bonus.session === null ? 'guest' : bonus.progress?.invitationCode,
);
const popupOpen = computed({
  get: () =>
    Boolean(active.value) &&
    props.announcementsDone &&
    !!promotionOwner.value &&
    !home.dismissedCashBonusPromotions.has(promotionOwner.value) &&
    !bonus.loadFailed &&
    status.value !== 'PAID',
  set: (shown) => {
    if (!shown) dismissPromotion();
  },
});

function dismissPromotion() {
  if (promotionOwner.value)
    home.dismissedCashBonusPromotions.add(promotionOwner.value);
}

function openBonus() {
  dismissPromotion();
  if (status.value === 'READY') void bonus.claim();
  if (status.value === 'NEW') {
    if (bonus.session === null) return signIn();
    void bonus.joinBonus();
  }
  return router.push({ name: 'cash-bonus' });
}
</script>

<template>
  <template v-if="active">
    <button
      class="cash-bonus-promotion"
      type="button"
      :disabled="actionDisabled"
      @click="openBonus"
    >
      <BonusHero :amount="amount" :label="title" layout="banner">
        <BonusProgress
          v-if="
            progress !== undefined && status !== 'PAID' && status !== 'READY'
          "
          :label="t('cashBonus.progress')"
          :value="progress"
          show-value
        />
        <span class="cash-bonus-gold-button cash-bonus-promotion__action">
          {{ actionLabel }}
          <van-icon name="arrow" aria-hidden="true" />
        </span>
      </BonusHero>
    </button>

    <BonusDialog v-model="popupOpen" :label="t('cashBonus.name', { amount })">
      <div class="cash-bonus-popup">
        <BonusHero :amount="amount" :label="title">
          <span v-if="status === 'NEW'">{{ t('cashBonus.intro') }}</span>
          <span v-else-if="status === 'READY'">
            {{ t('cashBonus.ready.description') }}
          </span>
          <BonusProgress
            v-else-if="progress !== undefined"
            :label="t('cashBonus.progress')"
            :value="progress"
            show-value
          />
          <van-button
            block
            class="cash-bonus-gold-button"
            :disabled="actionDisabled"
            @click="openBonus"
          >
            {{ actionLabel }}
          </van-button>
          <button
            class="cash-bonus-text-button cash-bonus-popup__rules"
            type="button"
            @click="rulesOpen = true"
          >
            {{ t('cashBonus.rules.open') }}
          </button>
        </BonusHero>
        <button
          class="cash-bonus-text-button cash-bonus-popup__close"
          type="button"
          :aria-label="t('cashBonus.close')"
          @click="dismissPromotion"
        >
          <van-icon name="cross" aria-hidden="true" />
        </button>
      </div>
    </BonusDialog>
    <BonusRules v-model="rulesOpen" />
  </template>
</template>

<style scoped lang="scss">
.cash-bonus-promotion {
  display: block;
  width: 100%;
  padding: 0;
  text-align: start;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: var(--radius-card);

  &__action {
    justify-self: start;
    min-height: 33px;
    padding: 5px 10px;
    font-size: 0.78rem;
  }
}

.cash-bonus-popup {
  position: relative;

  &__rules {
    color: #cde7e8;
  }

  &__close {
    position: absolute;
    inset: 8px 8px auto auto;
    width: 44px;
    padding: 0;
    font-size: 18px;
    color: #e7f3f4;
    background: #324e5bc2;
    border-radius: 50%;
  }
}
</style>
