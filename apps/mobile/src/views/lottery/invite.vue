<script setup lang="ts">
import type { LotteryApi } from '#/api/core/lottery';

import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getTeamOverview } from '#/api/core';
import { getLotteryActivity, getLotteryEntries } from '#/api/core/lottery';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { useInvitationSharing } from '#/composables/use-invitation-sharing';

import LotteryActionBar from './components/action-bar.vue';
import CopyIcon from './components/copy-icon.vue';
import InvitationSteps from './components/invitation-steps.vue';
import { formatPrizeAmount, lotteryTierMessageKeys } from './presentation';

import './lottery.css';

const { t, locale } = useI18n();
const activity = ref<LotteryApi.Activity | null>(null);
const invitationCode = ref('');
const entryCount = ref(0);
const loading = ref(false);
const failed = ref(false);
const cardVisible = ref(false);
const {
  invitationLink,
  qrCodeDataUrl,
  qrCodeLoading,
  qrCodeError,
  copyInvitation,
} = useInvitationSharing(invitationCode);

async function load() {
  if (loading.value) return;
  loading.value = true;
  failed.value = false;
  try {
    const [round, overview] = await Promise.all([
      getLotteryActivity(),
      getTeamOverview(),
    ]);
    const entries = round
      ? await getLotteryEntries({
          currentPage: 1,
          pageSize: 1,
          roundId: round.id,
        })
      : null;
    activity.value = round;
    entryCount.value = entries?.totalCount ?? 0;
    invitationCode.value = overview.invitationCode;
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
function copyLink() {
  return copyInvitation(invitationLink.value, t('invite.copyLinkSuccess'));
}
onMounted(load);
</script>

<template>
  <main class="mobile-page lottery-screen lottery-invite">
    <NavBar
      left-arrow
      left-arrow-fallback="/lottery"
      :title="t('lottery.invite')"
    />
    <div class="mobile-page__content">
      <van-skeleton v-if="loading" title :row="8" />
      <EmptyState v-else-if="failed" :description="t('lottery.loadFailed')">
        <van-button plain @click="load">
          {{ t('lottery.retry') }}
        </van-button>
      </EmptyState>
      <template v-else-if="activity">
        <header class="lottery-screen__intro lottery-invite__intro">
          <h1>{{ t('lottery.inviteTitle') }}</h1>
          <div class="lottery-invite__orbit">
            <van-loading v-if="qrCodeLoading" />
            <p v-else-if="qrCodeError" class="lottery-invite__qr-error">
              {{ t('invite.qrUnavailable') }}
            </p>
            <img
              v-else-if="qrCodeDataUrl"
              :src="qrCodeDataUrl"
              :alt="t('invite.qrAlt')"
            />
            <span>{{ t('lottery.qrCaption') }}</span>
          </div>
          <p>{{ t('lottery.inviteHint') }}</p>
        </header>
        <p
          v-if="activity.progressStatus === 'NOT_STARTED'"
          class="lottery-screen__notice"
        >
          {{
            t('lottery.upcomingHint', {
              time: formatDateTime(activity.startTime, activity.timeZone),
            })
          }}
        </p>
        <section class="lottery-screen__section">
          <div class="lottery-invite__code">
            <div>
              <span>{{ t('lottery.yourCode') }}</span>
              <strong>{{ invitationCode }}</strong>
            </div>
            <button
              class="lottery-invite__copy"
              type="button"
              :aria-label="t('lottery.copyCode')"
              @click="
                copyInvitation(invitationCode, t('invite.copyCodeSuccess'))
              "
            >
              <CopyIcon />
            </button>
          </div>
          <div class="lottery-invite__link">
            <label for="lottery-invite-link">{{ t('lottery.yourLink') }}</label>
            <div>
              <input
                id="lottery-invite-link"
                readonly
                :value="invitationLink"
              /><button
                class="lottery-invite__copy"
                type="button"
                :aria-label="t('lottery.copyLink')"
                @click="copyLink"
              >
                <CopyIcon />
              </button>
            </div>
          </div>
          <div class="lottery-invite__actions">
            <van-button block type="primary" @click="copyLink">
              <span>{{ t('lottery.copyLink') }}</span>
              <CopyIcon />
            </van-button>
            <van-button
              block
              plain
              :disabled="!qrCodeDataUrl"
              @click="cardVisible = true"
            >
              <span>{{ t('lottery.viewInviteCard') }}</span>
              <van-icon name="share-o" aria-hidden="true" />
            </van-button>
          </div>
        </section>
        <section class="lottery-screen__section">
          <div class="lottery-screen__heading">
            <h2>{{ t('lottery.inviteProgress') }}</h2>
          </div>
          <div class="lottery-invite__progress">
            <div>
              <strong>{{
                new Intl.NumberFormat(locale).format(entryCount)
              }}</strong>
              <span>{{ t('lottery.qualifyingFriends') }}</span>
            </div>
            <span class="lottery-invite__equals" aria-hidden="true">=</span>
            <div>
              <strong>{{
                new Intl.NumberFormat(locale).format(entryCount)
              }}</strong>
              <span>{{ t('lottery.myNumbers') }}</span>
            </div>
          </div>
        </section>
        <section class="lottery-screen__section">
          <div class="lottery-screen__heading">
            <h2>{{ t('lottery.howToEnter') }}</h2>
          </div>
          <InvitationSteps />
        </section>
      </template>
      <EmptyState v-else :description="t('lottery.noActivity')">
        <p class="lottery-screen__copy">{{ t('lottery.noActivityHint') }}</p>
        <van-button plain to="/lottery/history">
          {{ t('lottery.history') }}
        </van-button>
      </EmptyState>
    </div>
    <LotteryActionBar
      v-if="!loading && !failed"
      :copy="Boolean(activity)"
      :history="!activity"
      :disabled="!invitationLink"
      @copy="copyLink"
    />
    <van-popup
      v-model:show="cardVisible"
      class="lottery-invite__popup"
      position="bottom"
      round
      safe-area-inset-bottom
      teleport="body"
      :aria-label="t('lottery.inviteCardTitle')"
    >
      <button
        class="lottery-screen__close"
        type="button"
        :aria-label="t('lottery.close')"
        @click="cardVisible = false"
      >
        <van-icon name="cross" aria-hidden="true" />
      </button>
      <div v-if="activity" class="lottery-invite__card">
        <span class="lottery-invite__brand">qi.</span>
        <h2>{{ t('lottery.inviteCardTitle') }}</h2>
        <p v-if="activity.prizes[0]">
          {{
            t(
              'lottery.prizeSummary',
              {
                tier: t(lotteryTierMessageKeys[activity.prizes[0].tier]),
                count: activity.prizes[0].slotCount,
                amount: formatPrizeAmount(activity.prizes[0].amount, locale),
              },
              activity.prizes[0].slotCount,
            )
          }}
        </p>
        <img :src="qrCodeDataUrl" :alt="t('invite.qrAlt')" />
        <strong>{{ t('lottery.yourCode') }} {{ invitationCode }}</strong>
        <p>{{ t('lottery.inviteCardHint') }}</p>
      </div>
      <van-button block type="primary" @click="copyLink">
        {{ t('lottery.copyLink') }}
      </van-button>
    </van-popup>
  </main>
</template>

<style scoped lang="scss">
.lottery-invite {
  &__intro {
    text-align: center;
  }

  &__orbit {
    position: relative;
    display: grid;
    place-items: center;
    width: 238px;
    height: 238px;
    margin: 25px auto;
    background: var(--color-recessed);
    border: 1px solid var(--color-border);
    border-radius: 50%;
    box-shadow: inset 0 0 0 14px var(--color-canvas);
  }

  &__orbit img {
    width: 144px;
    height: 144px;
    border-radius: var(--radius-field);
  }

  &__orbit > span {
    position: absolute;
    bottom: -10px;
    padding: 5px 12px;
    font-size: 11px;
    color: var(--color-on-primary);
    text-align: center;
    background: var(--color-primary);
    border-radius: 8px;
  }

  &__qr-error {
    max-width: 170px;
    margin: 0;
    font-size: 12px;
    line-height: 1.6;
    color: var(--color-text-2);
  }

  &__code {
    display: flex;
    gap: 10px;
    align-items: center;
    justify-content: space-between;
    padding: 18px 0;
    border-bottom: 1px dashed var(--color-edge);
  }

  &__code span,
  &__link label {
    display: block;
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__code strong {
    display: block;
    font-size: 36px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.5;
    letter-spacing: 0.12em;
  }

  &__copy {
    display: grid;
    flex-shrink: 0;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    font-size: 22px;
    color: var(--color-primary);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: var(--radius-button);
  }

  &__link {
    padding: 18px 0;
  }

  &__link > div {
    display: flex;
    gap: 5px;
    align-items: center;
  }

  &__link input {
    width: 100%;
    min-width: 0;
    padding: 12px 0;
    text-overflow: ellipsis;
    font-size: 12px;
    color: var(--color-text);
    background: transparent;
    border: 0;
  }

  &__actions {
    display: grid;
    gap: 10px;
  }

  &__actions .van-button {
    min-height: 50px;
    border-radius: var(--radius-button);
  }

  &__actions :deep(.van-button__text) {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: center;
  }

  &__actions :deep(svg),
  &__actions :deep(.van-icon) {
    font-size: 20px;
  }

  &__progress {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
    gap: 12px;
    align-items: center;
    padding: 20px 0;
    border-top: 1px solid var(--color-edge);
    border-bottom: 1px solid var(--color-edge);
  }

  &__progress > div {
    text-align: center;
  }

  &__progress strong {
    display: block;
    font-size: 38px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.4;
    overflow-wrap: anywhere;
  }

  &__progress span {
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__progress &__equals {
    font-size: 24px;
    color: var(--color-primary);
  }

  &__popup {
    left: max(0px, calc((100vw - var(--mobile-page-width)) / 2));
    width: 100%;
    max-width: var(--mobile-page-width);
    max-height: 90dvh;
    padding: 30px 20px calc(24px + env(safe-area-inset-bottom));
    color: var(--color-text);
    background: var(--color-surface-solid);
  }

  &__card {
    padding: 18px 14px;
    margin: 0 0 18px;
    text-align: center;
    background: var(--color-recessed);
    border-radius: var(--radius-card);
  }

  &__brand {
    font-size: 38px;
    font-weight: 600;
    letter-spacing: -0.04em;
  }

  &__card h2 {
    margin: 12px 0;
    font-size: 23px;
  }

  &__card p {
    font-size: 13px;
    line-height: 1.7;
    color: var(--color-text-2);
  }

  &__card img {
    display: block;
    width: 154px;
    height: 154px;
    margin: 18px auto;
    border-radius: var(--radius-field);
  }
}
</style>
