<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import BonusDialog from './bonus-dialog.vue';

const shown = defineModel<boolean>({ required: true });
const { t } = useI18n();
</script>

<template>
  <BonusDialog v-model="shown" :label="t('cashBonus.rules.open')" sheet>
    <section class="cash-bonus-rules">
      <header class="cash-bonus-rules__header">
        <h2>{{ t('cashBonus.rules.open') }}</h2>
        <button
          class="cash-bonus-text-button"
          type="button"
          :aria-label="t('cashBonus.close')"
          @click="shown = false"
        >
          <van-icon name="cross" aria-hidden="true" />
        </button>
      </header>
      <ol class="cash-bonus-rules__list">
        <li>{{ t('cashBonus.rules.once') }}</li>
        <li>{{ t('cashBonus.rules.eligible') }}</li>
        <li>{{ t('cashBonus.rules.credit') }}</li>
        <li>{{ t('cashBonus.rules.changes') }}</li>
      </ol>
      <van-button block type="primary" @click="shown = false">
        {{ t('cashBonus.rules.accept') }}
      </van-button>
    </section>
  </BonusDialog>
</template>

<style scoped lang="scss">
.cash-bonus-rules {
  padding: 14px 22px max(22px, env(safe-area-inset-bottom));
  background: var(--color-surface-solid);

  &__header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
  }

  &__header h2 {
    margin: 0;
    font-size: 20px;
    font-weight: 650;
  }

  &__list {
    display: grid;
    gap: 14px;
    padding-inline-start: 24px;
    margin: 12px 0 22px;
    line-height: 1.5;
    color: var(--color-text-2);
    list-style: decimal;
  }

  &__list li {
    padding-inline-start: 8px;
  }

  &__list li::marker {
    font-weight: 700;
    color: var(--color-primary);
  }
}
</style>
