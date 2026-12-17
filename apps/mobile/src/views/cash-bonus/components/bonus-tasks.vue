<script setup lang="ts">
import type { CashBonusApi } from '#/api/core/cash-bonus';

import { computed } from 'vue';
import { useI18n } from 'vue-i18n';

import { referralTierMessageKeys } from '#/locales/message-keys';

import BonusProgress from './bonus-progress.vue';

const props = defineProps<{
  amount: string;
  progress: CashBonusApi.Tasks;
}>();
const { t } = useI18n();

const completed = computed(() => {
  const current = props.progress;
  if (current.status === 'VIP') return [];
  const steps = [t('cashBonus.vip.done', { level: current.requiredVipLevel })];
  if (current.status === 'FINAL' || current.status === 'READY') {
    steps.push(
      t(
        'cashBonus.invite.done',
        {
          count: current.inviteCount,
          level: current.inviteVipLevel,
        },
        current.inviteCount,
      ),
    );
  }
  if (current.status === 'READY') {
    steps.push(
      t(
        'cashBonus.final.done',
        {
          count: current.finalInviteCount,
          level: current.finalVipLevel,
          tier: t(referralTierMessageKeys[current.requiredReferralTier]),
        },
        current.finalInviteCount,
      ),
    );
  }
  return steps;
});

const requiredTier = computed(() => {
  const current = props.progress;
  return 'requiredReferralTier' in current
    ? t(referralTierMessageKeys[current.requiredReferralTier])
    : '';
});
</script>

<template>
  <details v-if="progress.status === 'READY'" class="cash-bonus-tasks__details">
    <summary>{{ t('cashBonus.completedSteps') }}</summary>
    <ul class="cash-bonus-tasks__completed">
      <li v-for="step in completed" :key="step">
        <van-icon name="passed" aria-hidden="true" />
        {{ step }}
      </li>
    </ul>
  </details>
  <ul v-else-if="completed.length" class="cash-bonus-tasks__completed">
    <li v-for="step in completed" :key="step">
      <van-icon name="passed" aria-hidden="true" />
      {{ step }}
    </li>
  </ul>

  <RouterLink
    v-if="progress.status === 'READY'"
    class="cash-bonus-text-button"
    :to="{ name: 'cash-bonus-friends' }"
  >
    {{ t('cashBonus.invite.view') }}
  </RouterLink>

  <section
    v-if="progress.status === 'VIP'"
    class="cash-bonus-card cash-bonus-tasks__card"
  >
    <span class="cash-bonus-tasks__icon" aria-hidden="true">
      <van-icon name="diamond-o" />
    </span>
    <h2>
      {{ t('cashBonus.vip.title', { level: progress.requiredVipLevel }) }}
    </h2>
    <p>{{ t('cashBonus.vip.description') }}</p>
    <dl class="cash-bonus-tasks__row">
      <dt>{{ t('cashBonus.vip.current') }}</dt>
      <dd>{{ t('cashBonus.vip.level', { level: progress.vipLevel }) }}</dd>
    </dl>
    <van-button block class="cash-bonus-gold-button" :to="{ name: 'market' }">
      {{ t('cashBonus.vip.buy') }}
    </van-button>
  </section>
  <section
    v-else-if="progress.status === 'INVITE'"
    class="cash-bonus-card cash-bonus-tasks__card"
  >
    <header class="cash-bonus-tasks__header">
      <span class="cash-bonus-tasks__icon" aria-hidden="true">
        <van-icon name="friends-o" />
      </span>
      <h2>{{ t('cashBonus.invite.title') }}</h2>
    </header>
    <p>
      {{
        t(
          'cashBonus.invite.description',
          {
            count: progress.inviteCount,
            level: progress.inviteVipLevel,
          },
          progress.inviteCount,
        )
      }}
    </p>
    <p class="cash-bonus-tasks__count">
      <strong>{{ progress.qualifiedFriendCount }}</strong> /
      {{ progress.inviteCount }}
    </p>
    <BonusProgress
      :label="t('cashBonus.friends.count')"
      :max="progress.inviteCount"
      :value="progress.qualifiedFriendCount"
    />
    <p class="cash-bonus-tasks__hint">
      {{
        t(
          progress.nextProgress >= 99
            ? 'cashBonus.invite.finish'
            : 'cashBonus.invite.next',
          {
            count: progress.nextRequiredCount,
            progress: progress.nextProgress,
          },
          progress.nextRequiredCount,
        )
      }}
    </p>
    <van-button block class="cash-bonus-gold-button" :to="{ name: 'invite' }">
      {{ t('cashBonus.invite.title') }}
    </van-button>
    <RouterLink
      class="cash-bonus-text-button"
      :to="{ name: 'cash-bonus-friends' }"
    >
      {{ t('cashBonus.invite.view') }}
    </RouterLink>
  </section>

  <section
    v-else-if="progress.status === 'FINAL'"
    class="cash-bonus-card cash-bonus-tasks__card cash-bonus-tasks__card--final"
  >
    <h2 class="cash-bonus-tasks__final-title">
      <van-icon name="star-o" aria-hidden="true" />
      {{ t('cashBonus.final.title') }}
    </h2>
    <i18n-t
      :keypath="
        progress.meetsReferralTier ||
        progress.finalQualifiedFriendCount >= progress.finalInviteCount
          ? 'cashBonus.final.one'
          : 'cashBonus.final.both'
      "
      scope="global"
      tag="p"
    >
      <template #amount>
        <strong>{{ amount }}</strong>
      </template>
    </i18n-t>
    <div class="cash-bonus-tasks__requirement">
      <dl class="cash-bonus-tasks__row">
        <dt>{{ t('cashBonus.final.tier', { tier: requiredTier }) }}</dt>
        <dd v-if="progress.meetsReferralTier" class="cash-bonus-tasks__done">
          <van-icon name="passed" aria-hidden="true" />
          {{ t('cashBonus.completed') }}
        </dd>
        <dd v-else>
          {{ t(referralTierMessageKeys[progress.referralTier]) }}
        </dd>
      </dl>
      <van-button
        v-if="!progress.meetsReferralTier"
        block
        plain
        :to="{
          name: 'referral-tier-desc',
          query: { tier: progress.requiredReferralTier.toLowerCase() },
        }"
      >
        {{ t('cashBonus.final.how', { tier: requiredTier }) }}
      </van-button>
    </div>
    <div class="cash-bonus-tasks__requirement">
      <dl class="cash-bonus-tasks__row">
        <dt>
          {{ t('cashBonus.final.friends', { level: progress.finalVipLevel }) }}
        </dt>
        <dd>
          {{
            Math.min(
              progress.finalQualifiedFriendCount,
              progress.finalInviteCount,
            )
          }}
          / {{ progress.finalInviteCount }}
        </dd>
      </dl>
      <p
        v-if="progress.finalQualifiedFriendCount >= progress.finalInviteCount"
        class="cash-bonus-tasks__done"
      >
        <van-icon name="passed" aria-hidden="true" />
        {{ t('cashBonus.completed') }}
      </p>
      <template v-else>
        <BonusProgress
          :label="t('cashBonus.friends.count')"
          :max="progress.finalInviteCount"
          :segments="Math.min(progress.finalInviteCount, 5)"
          :value="progress.finalQualifiedFriendCount"
        />
        <van-button
          block
          class="cash-bonus-gold-button"
          :to="{ name: 'invite' }"
        >
          {{ t('cashBonus.invite.title') }}
        </van-button>
      </template>
      <RouterLink
        class="cash-bonus-text-button"
        :to="{ name: 'cash-bonus-friends' }"
      >
        {{ t('cashBonus.invite.view') }}
      </RouterLink>
    </div>
  </section>
</template>

<style scoped lang="scss">
.cash-bonus-tasks {
  &__card {
    display: grid;
    gap: 12px;
  }

  &__card p {
    margin: 0;
  }

  &__card--final {
    background: color-mix(
      in srgb,
      var(--color-surface-solid) 94%,
      var(--color-warning)
    );
    border: 1px solid color-mix(in srgb, var(--color-warning) 52%, transparent);
  }

  &__card--final strong,
  &__final-title {
    color: var(--tier-gold);
  }

  &__header {
    display: flex;
    gap: 12px;
    align-items: center;
  }

  &__icon {
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    font-size: 22px;
    color: var(--color-primary);
    background-color: var(--color-surface-soft);
    border-radius: 12px;
  }

  &__details {
    padding-inline: 6px;
    color: var(--color-text-2);
  }

  &__details summary {
    min-height: 44px;
    padding: 12px 0;
    font-size: 14px;
    cursor: pointer;
  }

  &__completed {
    display: grid;
    gap: 10px;
    padding-inline: 6px;
    margin: 0;
    font-size: 14px;
    color: var(--color-success);
  }

  &__completed li,
  &__done {
    display: flex;
    gap: 8px;
    align-items: center;
    color: var(--color-success);
  }

  &__row {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    align-items: baseline;
    justify-content: space-between;
    margin: 0;
    font-size: 14px;
  }

  &__row dd {
    margin: 0;
    font-weight: 650;
  }

  &__hint {
    font-size: 14px;
  }

  &__count strong {
    font-size: 29px;
    font-weight: 700;
    color: var(--color-text);
  }

  &__requirement {
    display: grid;
    gap: 10px;
    padding-top: 14px;
    border-top: 1px solid var(--color-edge);
  }

  &__requirement p {
    color: var(--color-success);
  }
}
</style>
