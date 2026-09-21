<script setup lang="ts">
import type { ReferralApi } from '#/api/core';

import { computed, onMounted, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import QRCode from 'qrcode';

import { getReferralLevelRates, getTeamOverview } from '#/api/core';
import posterBackgroundImage from '#/assets/images/invite/hero-background.webp';
import NavBar from '#/components/nav-bar/index.vue';

const dataError = ref(false);
const dataLoading = ref(false);
const everDepositedCustomerCount = ref('0');
const levelRates = ref<ReferralApi.LevelRates>({
  level1Rate: '--',
  level2Rate: '--',
  level3Rate: '--',
});
const qrCodeDataUrl = ref('');
const qrCodeError = ref(false);
const qrCodeLoading = ref(false);
const router = useRouter();
const { t } = useI18n();

const invitationCode = ref('');
const todayTeamSize = ref('0');
const todayNewEverDepositedCustomerCount = ref('0');
const inviteSummary = computed(
  () =>
    [
      {
        icon: 'passed',
        key: 'ever-deposited-customers',
        label: 'team.summary.everDepositedCustomers',
        value: everDepositedCustomerCount.value,
      },
      {
        icon: 'add-o',
        key: 'new-today',
        label: 'team.summary.todayTeamSize',
        value: todayTeamSize.value,
      },
      {
        icon: 'fire-o',
        key: 'new-ever-deposited-today',
        label: 'team.summary.todayNewEverDepositedCustomers',
        value: todayNewEverDepositedCustomerCount.value,
      },
    ] as const,
);
const commissionItems = computed(
  () =>
    [
      {
        description: 'invite.level1Commission',
        rate: `${levelRates.value.level1Rate}%`,
      },
      {
        description: 'invite.level2Commission',
        rate: `${levelRates.value.level2Rate}%`,
      },
      {
        description: 'invite.level3Commission',
        rate: `${levelRates.value.level3Rate}%`,
      },
    ] as const,
);
const invitationLink = computed(() => {
  if (!invitationCode.value) return '';
  const href = router.resolve({
    name: 'register',
    query: { inviteCode: invitationCode.value },
  }).href;
  return new URL(href, window.location.origin).href;
});

async function loadInviteData() {
  if (dataLoading.value) return;
  dataLoading.value = true;
  dataError.value = false;
  try {
    const [overview, rates] = await Promise.all([
      getTeamOverview(),
      getReferralLevelRates(),
    ]);
    invitationCode.value = overview.invitationCode;
    everDepositedCustomerCount.value = overview.everDepositedCustomerCount;
    todayTeamSize.value = overview.todayTeamSize;
    todayNewEverDepositedCustomerCount.value =
      overview.todayNewEverDepositedCustomerCount;
    levelRates.value = rates;
  } catch {
    dataError.value = true;
  } finally {
    dataLoading.value = false;
  }
}

onMounted(() => {
  void loadInviteData();
});

watch(
  invitationLink,
  async (link, _, onCleanup) => {
    let active = true;
    onCleanup(() => {
      active = false;
    });
    qrCodeDataUrl.value = '';
    qrCodeError.value = false;
    if (!link) {
      qrCodeLoading.value = false;
      return;
    }
    qrCodeLoading.value = true;
    try {
      const dataUrl = await QRCode.toDataURL(link, {
        color: { dark: '#111827', light: '#ffffff' },
        errorCorrectionLevel: 'H',
        margin: 4,
        width: 512,
      });
      if (active) qrCodeDataUrl.value = dataUrl;
    } catch {
      if (active) qrCodeError.value = true;
    } finally {
      if (active) qrCodeLoading.value = false;
    }
  },
  { immediate: true },
);

async function copyInvitation(value: string, successMessage: string) {
  try {
    if (!value) throw new Error('Invitation unavailable');
    if (!navigator.clipboard?.writeText)
      throw new Error('Clipboard unavailable');
    await navigator.clipboard.writeText(value);
    showToast({ message: successMessage, type: 'success' });
  } catch {
    showToast({ message: t('invite.copyFailure'), type: 'fail' });
  }
}
</script>

<template>
  <main class="mobile-page invite-page">
    <NavBar left-arrow fixed placeholder />

    <section class="invite-page__hero" aria-labelledby="invite-heading">
      <img
        class="invite-page__poster-background"
        :src="posterBackgroundImage"
        alt=""
      />
      <h1 id="invite-heading" class="invite-page__heading">
        {{ t('invite.heading') }}
      </h1>
      <div class="invite-page__qr-frame">
        <van-loading
          v-if="dataLoading || qrCodeLoading"
          class="invite-page__qr-status"
          color="var(--color-primary)"
        />
        <div
          v-else-if="dataError"
          class="invite-page__qr-status invite-page__qr-status--error"
        >
          <van-icon name="warning-o" />
          <span>{{ t('invite.loadError') }}</span>
          <van-button data-invite-retry size="small" @click="loadInviteData">
            {{ t('invite.retry') }}
          </van-button>
        </div>
        <div
          v-else-if="qrCodeError"
          class="invite-page__qr-status invite-page__qr-status--error"
        >
          <van-icon name="warning-o" />
          <span>{{ t('invite.qrUnavailable') }}</span>
        </div>
        <img
          v-else-if="qrCodeDataUrl"
          class="invite-page__qr-image"
          :src="qrCodeDataUrl"
          :alt="t('invite.qrAlt')"
        />
      </div>
      <div class="invite-page__actions">
        <van-button
          block
          data-copy="code"
          :disabled="!invitationCode"
          icon="description"
          type="primary"
          @click="copyInvitation(invitationCode, t('invite.copyCodeSuccess'))"
        >
          {{ t('invite.copyCode') }}
        </van-button>
        <van-button
          block
          class="invite-page__link-button"
          data-copy="link"
          :disabled="!invitationLink"
          icon="link-o"
          @click="copyInvitation(invitationLink, t('invite.copyLinkSuccess'))"
        >
          {{ t('invite.copyLink') }}
        </van-button>
      </div>
    </section>

    <section class="invite-page__summary" :aria-label="t('team.summary.title')">
      <dl class="invite-page__summary-grid">
        <div
          v-for="item in inviteSummary"
          :key="item.key"
          class="invite-page__summary-item"
          :data-invite-summary="item.key"
        >
          <dt class="invite-page__summary-label">
            <van-icon :name="item.icon" aria-hidden="true" />
            <span>{{ t(item.label) }}</span>
          </dt>
          <dd class="invite-page__summary-value">{{ item.value }}</dd>
        </div>
      </dl>
    </section>

    <section
      class="invite-page__details"
      :aria-label="t('invite.detailsTitle')"
    >
      <div class="invite-page__detail-row">
        <div class="invite-page__detail-copy">
          <strong class="invite-page__code">{{ invitationCode }}</strong>
        </div>
        <button
          class="invite-page__copy-control"
          type="button"
          :aria-label="t('invite.copyCode')"
          :title="t('invite.copyCode')"
          @click="copyInvitation(invitationCode, t('invite.copyCodeSuccess'))"
        >
          <van-icon name="description" />
        </button>
      </div>
      <div class="invite-page__detail-row">
        <div class="invite-page__detail-copy">
          <span class="invite-page__link">{{ invitationLink }}</span>
        </div>
        <button
          class="invite-page__copy-control"
          type="button"
          :aria-label="t('invite.copyLink')"
          :title="t('invite.copyLink')"
          @click="copyInvitation(invitationLink, t('invite.copyLinkSuccess'))"
        >
          <van-icon name="link-o" />
        </button>
      </div>
    </section>

    <section
      class="invite-page__recommendation"
      :aria-label="t('invite.recommendationTitle')"
    >
      <div class="invite-page__recommendation-lines">
        <span class="invite-page__recommendation-lead">
          {{ t('invite.recommendationLead') }}
        </span>
        <strong class="invite-page__recommendation-platform">
          {{ t('invite.recommendationPlatform') }}
        </strong>
        <span class="invite-page__recommendation-limit">
          {{ t('invite.recommendationLimit') }}
        </span>
        <strong class="invite-page__recommendation-scale">
          {{ t('invite.recommendationScale') }}
        </strong>
        <strong class="invite-page__recommendation-growth">
          {{ t('invite.recommendationGrowth') }}
        </strong>
        <span class="invite-page__recommendation-action">
          {{ t('invite.recommendationAction') }}
        </span>
      </div>
      <ul class="invite-page__commission-list">
        <li
          v-for="item in commissionItems"
          :key="item.description"
          :aria-label="t(item.description, { rate: item.rate })"
          class="invite-page__commission-item"
        >
          <i18n-t
            class="invite-page__commission-description"
            :keypath="item.description"
            scope="global"
            tag="span"
          >
            <template #rate>
              <strong class="invite-page__commission-rate">
                {{ item.rate }}
              </strong>
            </template>
          </i18n-t>
        </li>
      </ul>
      <p class="invite-page__reward-note">
        {{ t('invite.rewardNote') }}
      </p>
    </section>
  </main>
</template>

<style scoped lang="scss">
.invite-page {
  min-height: 100dvh;
  padding-bottom: max(8px, env(safe-area-inset-bottom));
  color: var(--color-text);
  background: var(--color-page-gradient);

  :deep(.van-nav-bar) {
    background: var(--color-nav);
    border-bottom: 1px solid var(--color-border);
  }

  &__hero,
  &__details,
  &__summary,
  &__recommendation {
    padding-right: 16px;
    padding-left: 16px;
  }

  &__hero {
    position: relative;
    display: flex;
    flex-direction: column;
    align-items: center;
    padding-top: 24px;
    padding-bottom: 24px;
    overflow: hidden;
    color: var(--color-text);
    text-align: center;
    background: var(--color-surface-solid);
    border-top: 1px solid var(--color-edge);
    isolation: isolate;

    > :not(.invite-page__poster-background) {
      position: relative;
      z-index: 1;
    }
  }

  &__poster-background {
    position: absolute;
    inset: 0;
    z-index: -1;
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    opacity: 0.22;
  }

  &__heading {
    max-width: 340px;
    margin: 0;
    font-size: 24px;
    font-weight: 550;
    line-height: 1.2;
    color: var(--color-text);
    letter-spacing: 0;
  }

  &__qr-frame {
    display: grid;
    place-items: center;
    width: min(184px, 58vw);
    aspect-ratio: 1;
    padding: 8px;
    margin-top: 16px;
    overflow: hidden;
    outline: 4px solid color-mix(in srgb, var(--color-text) 18%, transparent);
    outline-offset: 4px;
    background: var(--color-surface-solid);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-card);
  }

  &__qr-image {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: contain;
  }

  &__qr-status {
    color: var(--color-text-2);

    &--error {
      display: flex;
      flex-direction: column;
      gap: 8px;
      align-items: center;
      max-width: 160px;
      font-size: 12px;
      line-height: 1.4;
    }

    &--error .van-icon {
      font-size: 28px;
      color: var(--color-error);
    }
  }

  &__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
    width: 100%;
    margin-top: 16px;

    :deep(.van-button) {
      min-height: 44px;
      font-size: 16px;
      border-radius: var(--radius-card);
    }

    :deep(.van-button__text) {
      line-height: 1.25;
      white-space: normal;
    }
  }

  &__link-button {
    color: var(--color-on-primary);
    background: var(--color-accent);
    border-color: var(--color-accent);
  }

  &__details,
  &__summary,
  &__recommendation {
    padding-top: 16px;
    padding-bottom: 16px;
    background: var(--color-surface);
    border-top: 1px solid var(--color-border);
  }

  &__details {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }

  &__summary-grid {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 6px;
    margin: 0;
  }

  &__summary-item {
    display: grid;
    gap: 5px;
    align-content: center;
    justify-items: center;
    min-width: 0;
    min-height: 76px;
    padding: 8px 4px;
    text-align: center;
    background: color-mix(in srgb, var(--color-canvas) 24%, transparent);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);
  }

  &__summary-label {
    display: grid;
    gap: 4px;
    place-items: center;
    min-width: 0;
    font-size: 12px;
    line-height: 1.25;
    color: var(--color-text-2);

    .van-icon {
      font-size: 14px;
      color: var(--color-info);
    }
  }

  &__summary-value {
    margin: 0;
    font-size: 21px;
    font-weight: 720;
    line-height: 1;
  }

  &__detail-row {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 44px;
    gap: 8px;
    align-items: center;
    min-height: 64px;
    padding: 10px 12px;
    background: var(--color-page-gradient);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);
  }

  &__detail-copy {
    display: grid;
    gap: 8px;
    min-width: 0;
  }

  &__code {
    font-size: 18px;
    font-variant-numeric: tabular-nums;
    line-height: 1.25;
    letter-spacing: 0;
    white-space: nowrap;
  }

  &__link {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 12px;
    line-height: 1.45;
    color: var(--color-text);
    white-space: nowrap;
  }

  &__copy-control {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    padding: 0;
    font-size: 18px;
    color: var(--color-primary);
    cursor: pointer;
    background: var(--color-surface-soft);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-card);

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__recommendation {
    margin-top: 8px;
    background: var(--color-surface);
    border-top: 1px solid var(--color-edge);
  }

  &__recommendation-lines {
    display: grid;
    gap: 4px;
  }

  &__recommendation-lead,
  &__recommendation-platform,
  &__recommendation-limit,
  &__recommendation-scale,
  &__recommendation-growth,
  &__recommendation-action {
    display: block;
    letter-spacing: 0;
  }

  &__recommendation-lead {
    font-size: 14px;
    line-height: 1.4;
  }

  &__recommendation-platform,
  &__recommendation-growth {
    font-size: 16px;
    line-height: 1.35;
    color: var(--color-primary);
  }

  &__recommendation-limit {
    margin-top: 8px;
    font-size: 12px;
    line-height: 1.4;
    color: var(--color-text-2);
  }

  &__recommendation-scale {
    font-size: 26px;
    line-height: 1.15;
    color: var(--color-success);
  }

  &__recommendation-action {
    padding: 8px 0;
    margin-top: 8px;
    font-size: 14px;
    font-weight: 550;
    line-height: 1.4;
    border-top: 1px solid var(--color-primary);
    border-bottom: 1px solid var(--color-primary);
  }

  &__commission-list {
    display: grid;
    gap: 8px;
    padding: 0;
    margin: 16px 0 0;
    list-style: none;
  }

  &__commission-item {
    padding: 10px 12px;
    font-size: 12px;
    line-height: 1.4;
    background: var(--color-surface-soft);

    &:nth-child(2) {
      border-left-color: var(--color-info);
    }

    &:nth-child(3) {
      border-left-color: var(--color-success);
    }
  }

  &__commission-description {
    display: block;
  }

  &__commission-rate {
    color: var(--color-primary);
  }

  &__reward-note {
    padding-top: 8px;
    margin-top: 8px;
    font-size: 14px;
    font-weight: 550;
    line-height: 1.4;
    color: var(--color-primary);
    border-top: 1px solid var(--color-border);
  }
}

@media (max-width: 359px) {
  .invite-page {
    &__hero,
    &__details,
    &__summary,
    &__recommendation {
      padding-right: 12px;
      padding-left: 12px;
    }
  }
}

@media (min-width: 600px) {
  .invite-page {
    &__hero,
    &__details,
    &__summary,
    &__recommendation {
      padding-right: 20px;
      padding-left: 20px;
    }
  }
}
</style>
