<script setup lang="ts">
import type { ContentApi } from '#/api/core';

import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import {
  getApplicableAnnouncements,
  getCustomerSupportSettings,
  getEnabledBanners,
  getEnabledNewsPage,
} from '#/api/core';
import Service from '#/assets/icon/service.png';
import Logo from '#/assets/images/logo/logo-less.png';
import appDownloadImage from '#/assets/images/nav/app-download.png';
import channelImage from '#/assets/images/nav/channel.png';
import inviteImage from '#/assets/images/nav/invite.png';
import rechargeImage from '#/assets/images/nav/recharge.png';
import serviceImage from '#/assets/images/nav/service.png';
import withdrawalImage from '#/assets/images/nav/withdraw.png';
import NavBar from '#/components/nav-bar/index.vue';
import { useHomeStore } from '#/stores';
import NoticeDialog from '#/views/components/notice/index.vue';

const HOME_NEWS_SLOT_COUNT = 4;

const { t } = useI18n();
const router = useRouter();
const homeStore = useHomeStore();

const announcementQueue = ref<ContentApi.AnnouncementDetail[]>([]);
const banners = ref<ContentApi.BannerCarouselItem[]>([]);
const news = ref<ContentApi.NewsSummary[]>([]);
const supportSettings = ref<ContentApi.CustomerSupportSettings | null>(null);
const announcementOpen = ref(false);
const supportSheetOpen = ref(false);
const refreshing = ref(false);
const bannerLoading = ref(true);
const bannerFailed = ref(false);
const newsLoading = ref(true);
const newsFailed = ref(false);
const announcementFailed = ref(false);
const supportLoading = ref(true);
const supportFailed = ref(false);

const newsSlots = computed(() =>
  Array.from({ length: HOME_NEWS_SLOT_COUNT }, (_, index) => news.value[index]),
);
const announcement = computed(() => announcementQueue.value[0] ?? null);

async function loadBanners() {
  bannerLoading.value = true;
  bannerFailed.value = false;
  try {
    banners.value = await getEnabledBanners();
  } catch {
    banners.value = [];
    bannerFailed.value = true;
  } finally {
    bannerLoading.value = false;
  }
}

async function loadNews() {
  newsLoading.value = true;
  newsFailed.value = false;
  try {
    const result = await getEnabledNewsPage({
      currentPage: 1,
      pageSize: HOME_NEWS_SLOT_COUNT,
    });
    news.value = result.list;
  } catch {
    news.value = [];
    newsFailed.value = true;
  } finally {
    newsLoading.value = false;
  }
}

async function loadAnnouncements() {
  announcementQueue.value = [];
  announcementOpen.value = false;
  announcementFailed.value = false;
  try {
    const announcements = await getApplicableAnnouncements();
    announcementQueue.value = announcements.filter(
      ({ id }) => !homeStore.hasAnnouncementBeenShown(id),
    );
    announcementOpen.value = announcementQueue.value.length > 0;
  } catch {
    announcementFailed.value = true;
  }
}

function onAnnouncementAcknowledged() {
  const activeQueueItem = announcement.value;
  if (!activeQueueItem) return;
  homeStore.markAnnouncementShown(activeQueueItem.id);
  announcementQueue.value = announcementQueue.value.slice(1);
  announcementOpen.value = announcementQueue.value.length > 0;
}

async function loadSupportSettings() {
  supportLoading.value = true;
  supportFailed.value = false;
  supportSettings.value = null;
  try {
    supportSettings.value = await getCustomerSupportSettings();
  } catch {
    supportFailed.value = true;
  } finally {
    supportLoading.value = false;
  }
}

async function refreshHome() {
  refreshing.value = true;
  try {
    await Promise.all([
      loadBanners(),
      loadNews(),
      loadAnnouncements(),
      loadSupportSettings(),
    ]);
  } finally {
    refreshing.value = false;
  }
}

function openService() {
  return router.push({ name: 'service' });
}

function openInvite() {
  return router.push({ name: 'invite' });
}

function openDeposit() {
  return router.push({ name: 'deposit' });
}

function openWithdrawal() {
  return router.push({ name: 'withdraw' });
}

function openSupportSheet() {
  supportSheetOpen.value = true;
}

function openChannel() {
  const link = supportSettings.value?.telegramChannelLink;
  if (link) window.open(link, '_blank', 'noopener,noreferrer');
}

onMounted(refreshHome);
</script>

<template>
  <main class="mobile-page home-page">
    <NavBar fixed locale placeholder>
      <template #title>
        <img class="home-page__logo" :src="Logo" :alt="t('home.title')" />
      </template>
      <template #right>
        <button
          class="home-page__service-button"
          type="button"
          :aria-label="t('home.features.service')"
          @click="openService"
        >
          <img class="home-page__service-icon" :src="Service" alt="" />
        </button>
      </template>
    </NavBar>

    <van-pull-refresh
      v-model="refreshing"
      :pulling-text="t('home.states.pull')"
      :loosing-text="t('home.states.release')"
      :loading-text="t('home.states.refreshing')"
      @refresh="refreshHome"
    >
      <div class="home-page__content">
        <section class="home-page__carousel" :aria-label="t('home.carousel')">
          <van-skeleton v-if="bannerLoading" class="home-page__banner-state" />
          <div v-else-if="bannerFailed" class="home-page__banner-state">
            <span>{{ t('home.states.unavailable') }}</span>
            <van-button size="small" plain @click="loadBanners">
              {{ t('home.states.retry') }}
            </van-button>
          </div>
          <div v-else-if="banners.length === 0" class="home-page__banner-state">
            <img class="home-page__banner-placeholder" :src="Logo" alt="" />
          </div>
          <img
            v-else-if="banners.length === 1"
            class="home-page__banner"
            :src="banners[0]?.imageUrl"
            :alt="t('home.bannerAlt', { number: 1 })"
          />
          <van-swipe
            v-else
            :autoplay="3000"
            indicator-color="var(--color-accent)"
            lazy-render
          >
            <van-swipe-item v-for="(banner, index) in banners" :key="banner.id">
              <img
                class="home-page__banner"
                :src="banner.imageUrl"
                :alt="t('home.bannerAlt', { number: index + 1 })"
              />
            </van-swipe-item>
          </van-swipe>
        </section>

        <div
          v-if="announcementFailed"
          class="home-page__announcement-state"
          role="status"
        >
          <span>{{ t('home.notice.unavailable') }}</span>
          <van-button size="small" plain @click="loadAnnouncements">
            {{ t('home.states.retry') }}
          </van-button>
        </div>

        <button
          class="home-page__invite-action"
          type="button"
          :aria-label="t('home.invite')"
          @click="openInvite"
        >
          <img class="home-page__wide-banner" :src="inviteImage" alt="" />
        </button>

        <section
          class="home-page__features"
          :aria-label="t('home.features.label')"
        >
          <button class="home-page__feature" type="button" @click="openDeposit">
            <img class="home-page__feature-image" :src="rechargeImage" alt="" />
            <span class="home-page__feature-label">{{
              t('home.features.recharge')
            }}</span>
          </button>
          <button
            class="home-page__feature"
            type="button"
            @click="openWithdrawal"
          >
            <img
              class="home-page__feature-image"
              :src="withdrawalImage"
              alt=""
            />
            <span class="home-page__feature-label">{{
              t('home.features.withdrawal')
            }}</span>
          </button>
          <button
            class="home-page__feature"
            type="button"
            @click="openSupportSheet"
          >
            <img class="home-page__feature-image" :src="serviceImage" alt="" />
            <span class="home-page__feature-label">{{
              t('home.features.service')
            }}</span>
          </button>
          <button
            class="home-page__feature"
            type="button"
            :disabled="!supportSettings?.telegramChannelLink"
            @click="openChannel"
          >
            <img class="home-page__feature-image" :src="channelImage" alt="" />
            <span class="home-page__feature-label">{{
              t('home.features.channel')
            }}</span>
          </button>
        </section>

        <button
          class="home-page__banner-action"
          type="button"
          :aria-label="t('home.appDownload')"
          @click="openService"
        >
          <img class="home-page__wide-banner" :src="appDownloadImage" alt="" />
        </button>

        <section class="home-page__news" aria-labelledby="home-news-heading">
          <header class="home-page__news-header">
            <h2 id="home-news-heading" class="home-page__news-heading">
              {{ t('home.news.title') }}
            </h2>
            <RouterLink
              v-if="news.length > 0"
              class="home-page__news-more"
              :to="{ name: 'news-list' }"
            >
              <span>{{ t('home.news.more') }}</span>
              <van-icon name="arrow" aria-hidden="true" />
            </RouterLink>
          </header>

          <div v-if="newsFailed" class="home-page__news-state">
            <span>{{ t('home.states.unavailable') }}</span>
            <van-button size="small" plain @click="loadNews">
              {{ t('home.states.retry') }}
            </van-button>
          </div>
          <div v-else class="home-page__news-grid" :aria-busy="newsLoading">
            <template
              v-for="(item, index) in newsSlots"
              :key="item?.id ?? `slot-${index}`"
            >
              <RouterLink
                v-if="item"
                class="home-page__article"
                :to="{ name: 'news', params: { id: item.id } }"
                :aria-label="item.title"
              >
                <img
                  class="home-page__article-image"
                  :src="item.coverImageUrl"
                  :alt="item.title"
                />
                <div class="home-page__article-copy">
                  <h3 class="home-page__article-title">{{ item.title }}</h3>
                </div>
              </RouterLink>
              <div
                v-else
                class="home-page__article home-page__article--placeholder"
              >
                <van-loading v-if="newsLoading" size="22" />
                <span v-else>{{ t('home.news.placeholder') }}</span>
              </div>
            </template>
          </div>
        </section>
      </div>
    </van-pull-refresh>

    <NoticeDialog
      v-if="announcement"
      v-model="announcementOpen"
      :title="announcement.title"
      :content="announcement.body"
      :close-text="t('home.notice.close')"
      :confirm-text="t('home.notice.confirm')"
      @acknowledge="onAnnouncementAcknowledged"
    />

    <van-popup
      v-model:show="supportSheetOpen"
      class="home-page__support-sheet"
      position="bottom"
      round
    >
      <h2 class="home-page__support-title">{{ t('service.title') }}</h2>
      <div v-if="supportLoading" class="home-page__support-state">
        <van-loading />
      </div>
      <div v-else-if="supportFailed" class="home-page__support-state">
        <span>{{ t('service.unavailable') }}</span>
        <van-button size="small" plain @click="loadSupportSettings">
          {{ t('service.retry') }}
        </van-button>
      </div>
      <template v-else>
        <p class="home-page__support-hours">
          {{
            t('service.workingHoursValue', {
              hours: supportSettings?.supportHours,
            })
          }}
        </p>
        <a
          v-if="supportSettings?.telegramSupportLink"
          class="home-page__support-link"
          :href="supportSettings.telegramSupportLink"
          target="_blank"
          rel="noopener noreferrer"
        >
          {{ t('service.onlineServices') }}
        </a>
        <button v-else class="home-page__support-link" type="button" disabled>
          {{ t('service.onlineServices') }}
        </button>
        <a
          v-if="supportSettings?.telegramBotLink"
          class="home-page__support-link"
          :href="supportSettings.telegramBotLink"
          target="_blank"
          rel="noopener noreferrer"
        >
          {{ t('service.telegramBot') }}
        </a>
        <button v-else class="home-page__support-link" type="button" disabled>
          {{ t('service.telegramBot') }}
        </button>
        <p class="home-page__support-hint">{{ t('service.botHint') }}</p>
      </template>
    </van-popup>
  </main>
</template>

<style scoped lang="scss">
.home-page {
  padding-bottom: 10px;

  &__logo {
    display: block;
    width: 148px;
    object-fit: contain;
  }

  &__service-icon {
    display: block;
    width: 28px;
    height: 28px;
    object-fit: cover;
    border-radius: 6px;
  }

  &__service-button,
  &__invite-action,
  &__banner-action,
  &__feature {
    padding: 0;
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__service-button {
    display: grid;
    place-items: center;
    width: 32px;
    height: 32px;
    border-radius: 6px;
  }

  &__invite-action,
  &__banner-action {
    display: block;
    width: 100%;
    border-radius: 8px;
  }

  &__service-button:focus-visible,
  &__invite-action:focus-visible,
  &__banner-action:focus-visible,
  &__feature:focus-visible,
  &__news-more:focus-visible,
  &__article:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }

  &__content {
    display: grid;
    gap: 10px;
    padding: 0 10px;
  }

  &__carousel {
    aspect-ratio: 710 / 276;
    overflow: hidden;
    background: var(--color-surface-deep);
    border-radius: 8px;

    :deep(.van-swipe),
    :deep(.van-swipe__track),
    :deep(.van-swipe-item) {
      height: 100%;
    }
  }

  &__banner-state {
    display: grid;
    gap: 10px;
    place-items: center;
    width: 100%;
    height: 100%;
    padding: 16px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__announcement-state {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    min-height: 48px;
    color: var(--color-text-2);
  }

  &__banner-placeholder {
    width: min(42%, 150px);
    max-height: 62%;
    object-fit: contain;
  }

  &__banner,
  &__wide-banner,
  &__feature-image,
  &__article-image {
    display: block;
    width: 100%;
  }

  &__banner,
  &__feature-image {
    height: 100%;
    object-fit: cover;
  }

  &__wide-banner {
    height: auto;
    border-radius: 8px;
  }

  &__features {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  &__feature {
    position: relative;
    aspect-ratio: 400 / 179;
    overflow: hidden;
    border-radius: 8px;

    &:disabled {
      cursor: not-allowed;
      opacity: 0.55;
      filter: grayscale(0.8);
    }
  }

  &__feature-label {
    position: absolute;
    top: 50%;
    right: 2px;
    width: 56%;
    font-size: 16px;
    font-weight: 500;
    line-height: 1.2;
    color: var(--color-on-primary);
    text-align: center;
    transform: translateY(-50%);
  }

  &__news {
    padding: 14px 16px 16px;
    background: var(--color-surface);
    border-radius: 8px;
  }

  &__news-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 12px;
  }

  &__news-heading {
    margin: 0;
    font-size: 20px;
    font-weight: 500;
    line-height: 1.4;
    color: var(--color-text);
  }

  &__news-more {
    display: flex;
    gap: 2px;
    align-items: center;
    font-size: 14px;
    line-height: 1.4;
    color: var(--color-text);
    text-decoration: none;
  }

  &__news-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px 8px;
  }

  &__news-state {
    display: grid;
    gap: 10px;
    place-items: center;
    min-height: 226px;
    color: var(--color-text-2);
  }

  &__article {
    display: block;
    min-width: 0;
    min-height: 146px;
    overflow: hidden;
    color: var(--color-text);
    text-decoration: none;
    background: var(--color-canvas);
    border-radius: 4px;

    &--placeholder {
      display: grid;
      place-items: center;
      padding: 16px;
      color: var(--color-text-3);
      text-align: center;
      border: 1px dashed var(--color-border);
    }
  }

  &__article-image {
    aspect-ratio: 3 / 2;
    object-fit: cover;
  }

  &__article-copy {
    height: 54px;
    padding: 8px 10px;
    overflow: hidden;
  }

  &__article-title {
    display: -webkit-box;
    height: 38px;
    margin: 0;
    overflow: hidden;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    font-size: 14px;
    font-weight: 500;
    line-height: 19px;
    letter-spacing: 0;
    word-break: break-all;
  }

  &__support-sheet {
    display: grid;
    gap: 18px;
    padding: 24px 20px max(24px, env(safe-area-inset-bottom));
    color: var(--color-text);
    background: var(--color-surface);
  }

  &__support-title {
    margin: 0;
    font-size: 20px;
    line-height: 1.4;
    text-align: center;
  }

  &__support-hours {
    margin: 0;
    line-height: 1.6;
    text-align: center;
    overflow-wrap: anywhere;
  }

  &__support-hint {
    margin: 0;
    line-height: 1.6;
    color: var(--color-text-2);
    text-align: center;
    overflow-wrap: anywhere;
  }

  &__support-state {
    display: grid;
    gap: 12px;
    place-items: center;
    min-height: 112px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__support-link {
    display: grid;
    place-items: center;
    min-height: 44px;
    padding: 10px 16px;
    color: var(--color-on-primary);
    text-decoration: none;
    background: var(--color-primary);
    border: 0;
    border-radius: 8px;

    &:disabled {
      cursor: not-allowed;
      opacity: 0.5;
    }
  }
}

@media (max-width: 359px) {
  .home-page__feature-label {
    font-size: 14px;
  }
}
</style>
