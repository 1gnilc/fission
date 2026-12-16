<script setup lang="ts">
import type { VipLevelProgressState } from '#/composables/use-vip-level-progress';

import { computed } from 'vue';
import { useI18n } from 'vue-i18n';

import shield from '#/assets/images/vip-shield.svg';

import { getNextVipProgress, useVipLevelFormat } from './model';
import VipProgressBar from './vip-progress-bar.vue';

const props = defineProps<{
  compact?: boolean;
  state: VipLevelProgressState;
}>();

const { t } = useI18n();
const format = useVipLevelFormat();
const progress = computed(() =>
  props.state.kind === 'ready' ? props.state.progress : undefined,
);
const next = computed(
  () => progress.value && getNextVipProgress(progress.value),
);
const title = computed(() => {
  if (progress.value) return format.level(progress.value.vipLevel);
  return t(props.state.kind === 'guest' ? 'vipLevel.login' : 'vipLevel.title');
});
const description = computed(() => {
  if (next.value) {
    return t('vipLevel.remaining', {
      experience: format.experience(next.value.remainingExperience),
      level: format.level(next.value.nextVipLevel),
    });
  }
  if (progress.value) {
    return t(
      progress.value.rules.length === 0
        ? 'vipLevel.experienceTotal'
        : 'vipLevel.maxSummary',
      { experience: format.experience(progress.value.vipExperience) },
    );
  }
  if (props.state.kind === 'loading') return t('vipLevel.loading');
  return '';
});
</script>

<template>
  <RouterLink
    class="vip-level-entry"
    :class="{ 'vip-level-entry--compact': compact }"
    :to="{ name: 'vip-level' }"
  >
    <span class="vip-level-entry__line">
      <img
        class="vip-level-entry__shield"
        :src="shield"
        width="52"
        height="48"
        alt=""
      />
      <span>
        <strong class="vip-level-entry__title">{{ title }}</strong>
        <span v-if="description" class="vip-level-entry__description">
          {{ description }}
        </span>
      </span>
      <span class="vip-level-entry__open">
        <span v-if="state.kind !== 'guest'">{{ t('vipLevel.view') }}</span>
        <van-icon name="arrow" aria-hidden="true" />
      </span>
    </span>
    <VipProgressBar
      v-if="next"
      compact
      class="vip-level-entry__progress"
      :percentage="next.percentage"
    />
  </RouterLink>
</template>

<style scoped lang="scss">
@use './surface';

.vip-level-entry {
  display: block;
  padding: 14px 16px;
  text-decoration: none;
  border-radius: var(--radius-card);

  @include surface.surface;

  &--compact {
    padding: 12px 14px;
  }

  &__line {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr) auto;
    gap: 10px;
    align-items: center;
  }

  &__shield {
    display: block;
    width: 52px;
    height: auto;

    .vip-level-entry--compact & {
      width: 40px;
    }
  }

  &__title {
    display: block;
    font-size: 19px;
    font-weight: 650;
    line-height: 1.25;
    color: var(--vip-gold);

    .vip-level-entry--compact & {
      font-size: 16px;
    }
  }

  &__description,
  &__open {
    font-size: 12px;
    line-height: 1.4;
    color: var(--vip-muted);
    overflow-wrap: anywhere;
  }

  &__description {
    display: block;
    margin-top: 3px;
  }

  &__open {
    display: flex;
    gap: 3px;
    align-items: center;
    max-width: 88px;
    text-align: right;

    .van-icon {
      flex: 0 0 auto;
    }
  }

  &__progress {
    margin-top: 11px;
  }
}
</style>
