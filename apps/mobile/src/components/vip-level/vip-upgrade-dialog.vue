<script setup lang="ts">
import type { ProductPurchaseResult } from '#/api/core';

import { useId } from 'vue';
import { useI18n } from 'vue-i18n';

import shield from '#/assets/images/vip-shield.svg';

import { useVipLevelFormat } from './model';

defineProps<{
  result: Pick<
    ProductPurchaseResult,
    'earnedExperience' | 'previousVipLevel' | 'vipExperience' | 'vipLevel'
  >;
}>();

const emit = defineEmits<{ close: [] }>();
const titleId = useId();
const { t } = useI18n();
const format = useVipLevelFormat();
</script>

<template>
  <van-dialog
    :aria-labelledby="titleId"
    :show="true"
    :show-confirm-button="false"
    @keydown.esc="emit('close')"
    @update:show="!$event && emit('close')"
  >
    <section class="vip-upgrade-dialog">
      <img
        class="vip-upgrade-dialog__shield"
        :src="shield"
        width="116"
        height="107"
        alt=""
      />
      <h2 :id="titleId">
        {{ t('vipLevel.upgraded', { level: format.level(result.vipLevel) }) }}
      </h2>
      <p>
        {{
          t('market.purchaseSuccess', {
            experience: format.experience(result.earnedExperience),
          })
        }}
      </p>
      <div class="vip-upgrade-dialog__details">
        <span>{{
          t('vipLevel.transition', {
            previous: format.level(result.previousVipLevel),
            current: format.level(result.vipLevel),
          })
        }}</span>
        <span>{{
          t('vipLevel.experienceTotal', {
            experience: format.experience(result.vipExperience),
          })
        }}</span>
      </div>
      <van-button
        block
        type="primary"
        :to="{ name: 'vip-level' }"
        @click="emit('close')"
      >
        {{ t('vipLevel.viewFull') }}
      </van-button>
      <button
        class="vip-upgrade-dialog__dismiss"
        type="button"
        @click="emit('close')"
      >
        {{ t('vipLevel.dismiss') }}
      </button>
    </section>
  </van-dialog>
</template>

<style scoped lang="scss">
@use './surface';

.vip-upgrade-dialog {
  --van-button-primary-color: #172d32;
  --van-button-primary-background: #b7dee0;
  --van-button-primary-border-color: #b7dee0;
  --color-primary-active: #a6ced1;

  padding: 24px 22px 12px;
  text-align: center;
  overflow-wrap: anywhere;

  @include surface.surface;

  h2 {
    margin: 2px 0 4px;
    font-size: 23px;
    line-height: 1.25;
    color: var(--vip-gold);
  }

  p {
    margin: 0;
    font-size: 14px;
    color: var(--vip-muted);
  }

  &__shield {
    display: block;
    margin: 0 auto 6px;
  }

  &__details {
    display: flex;
    flex-wrap: wrap;
    gap: 4px 12px;
    justify-content: center;
    margin: 16px 0 20px;
    font-size: 13px;
    font-variant-numeric: tabular-nums;
  }

  &__dismiss {
    width: 100%;
    min-height: 44px;
    margin-top: 4px;
    color: var(--vip-muted);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: var(--radius-button);
  }
}
</style>
