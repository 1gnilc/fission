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
import Logo from '#/assets/images/logo/logo-less.png';
import NavBar from '#/components/nav-bar/index.vue';
import { useHomeStore } from '#/stores';
import { useCashBonusStore } from '#/stores/cash-bonus';
import HomePromotion from '#/views/cash-bonus/components/home-promotion.vue';
import NoticeDialog from '#/views/components/notice/index.vue';

const HOME_NEWS_PAGE_SIZE = 4;

const { t } = useI18n();
const router = useRouter();
const homeStore = useHomeStore();
const cashBonus = useCashBonusStore();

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
const announcementState = ref<'failed' | 'idle' | 'loading' | 'ready'>('idle');
const supportLoading = ref(true);
const supportFailed = ref(false);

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
      pageSize: HOME_NEWS_PAGE_SIZE,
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
  if (announcementState.value === 'loading') return;
  announcementQueue.value = [];
  announcementOpen.value = false;
  announcementState.value = 'loading';
  try {
    const announcements = await getApplicableAnnouncements();
    announcementQueue.value = announcements.filter(
      ({ id }) => !homeStore.hasAnnouncementBeenShown(id),
    );
    announcementOpen.value = announcementQueue.value.length > 0;
    announcementState.value = 'ready';
  } catch {
    announcementState.value = 'failed';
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
  try {
    supportSettings.value = await getCustomerSupportSettings();
  } catch {
    supportSettings.value = null;
    supportFailed.value = true;
  } finally {
    supportLoading.value = false;
  }
}

async function loadHome() {
  await Promise.all([
    loadBanners(),
    loadNews(),
    loadAnnouncements(),
    loadSupportSettings(),
  ]);
}

async function refreshHome() {
  refreshing.value = true;
  try {
    await Promise.all([loadHome(), cashBonus.refresh()]);
  } finally {
    refreshing.value = false;
  }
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

onMounted(() => void loadHome());
function openLottery() {
  return router.push({ name: 'lottery' });
}
</script>

<template>
  <main class="mobile-page home-page">
    <NavBar fixed locale placeholder />
    <van-pull-refresh
      v-model="refreshing"
      :pulling-text="t('home.states.pull')"
      :loosing-text="t('home.states.release')"
      :loading-text="t('home.states.refreshing')"
      @refresh="refreshHome"
    >
      <div class="home-page__content">
        <section class="home-page__carousel" :aria-label="t('home.carousel')">
          <van-skeleton
            v-if="bannerLoading && !banners.length"
            class="home-page__banner-state"
          />
          <div v-else-if="bannerFailed" class="home-page__banner-state">
            <span v-text="t('home.states.unavailable')"> </span>
            <van-button size="small" plain @click="loadBanners">
              {{ t('home.states.retry') }}
            </van-button>
          </div>
          <div v-else-if="banners.length === 0" class="home-page__banner-state">
            <img class="home-page__banner-placeholder" :src="Logo" alt="" />
          </div>
          <div v-else-if="banners.length === 1" class="home-page__media">
            <img
              class="home-page__banner"
              :src="banners[0]?.imageUrl"
              width="960"
              height="960"
              fetchpriority="high"
              :alt="t('home.bannerAlt', { number: 1 })"
            />
          </div>
          <van-swipe
            v-else
            :autoplay="3000"
            indicator-color="var(--color-accent)"
            lazy-render
          >
            <van-swipe-item v-for="(banner, index) in banners" :key="banner.id">
              <div class="home-page__media">
                <img
                  class="home-page__banner"
                  :src="banner.imageUrl"
                  width="960"
                  height="960"
                  :fetchpriority="index === 0 ? 'high' : 'low'"
                  decoding="async"
                  :alt="t('home.bannerAlt', { number: index + 1 })"
                />
              </div>
            </van-swipe-item>
          </van-swipe>
        </section>
        <div
          v-if="announcementState === 'failed'"
          class="home-page__announcement-state"
          role="status"
        >
          <span v-text="t('home.notice.unavailable')"> </span>
          <van-button size="small" plain @click="loadAnnouncements">
            {{ t('home.states.retry') }}
          </van-button>
        </div>
        <section
          class="home-page__features"
          :aria-label="t('home.features.label')"
        >
          <button class="home-page__feature" type="button" @click="openDeposit">
            <van-icon
              class="home-page__feature-image"
              name="down"
              aria-hidden="true"
            />
            <span class="home-page__feature-label">{{
              t('home.features.recharge')
            }}</span>
          </button>
          <button
            class="home-page__feature"
            type="button"
            @click="openWithdrawal"
          >
            <van-icon
              class="home-page__feature-image"
              name="upgrade"
              aria-hidden="true"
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
            <van-icon
              class="home-page__feature-image"
              name="service-o"
              aria-hidden="true"
            />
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
            <van-icon
              class="home-page__feature-image"
              name="guide-o"
              aria-hidden="true"
            />
            <span class="home-page__feature-label">{{
              t('home.features.channel')
            }}</span>
          </button>
        </section>
        <HomePromotion
          :announcements-done="
            (announcementState === 'ready' || announcementState === 'failed') &&
            !announcement &&
            !supportSheetOpen
          "
        />
        <div class="home-page__promotions">
          <button
            class="home-page__invite-action"
            type="button"
            :aria-label="t('home.invite')"
            @click="openInvite"
          >
            <van-icon name="friends-o" aria-hidden="true" />
            <span>
              <strong v-text="t('home.invite')"> </strong>
              <small v-text="t('home.inviteDescription')"> </small>
            </span>
            <van-icon name="arrow" aria-hidden="true" />
          </button>
          <button class="home-page__draw" type="button" @click="openLottery">
            <van-icon name="gift-o" aria-hidden="true" />
            <span>
              <strong v-text="t('lottery.title')"> </strong>
              <small v-text="t('lottery.myNumbers')"> </small>
            </span>
            <van-icon name="arrow" aria-hidden="true" />
          </button>
        </div>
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
              <span v-text="t('home.news.more')"> </span>
              <van-icon name="arrow" aria-hidden="true" />
            </RouterLink>
          </header>
          <div v-if="newsFailed" class="home-page__news-state">
            <span v-text="t('home.states.unavailable')"> </span>
            <van-button size="small" plain @click="loadNews">
              {{ t('home.states.retry') }}
            </van-button>
          </div>
          <div v-else class="home-page__news-grid" :aria-busy="newsLoading">
            <van-skeleton v-if="newsLoading && !news.length" title :row="2" />
            <RouterLink
              v-for="item in news"
              :key="item.id"
              class="home-page__article"
              :to="{ name: 'news', params: { id: item.id } }"
              :aria-label="item.title"
            >
              <img
                class="home-page__article-image"
                :src="item.coverImageUrl"
                loading="lazy"
                decoding="async"
                width="960"
                height="720"
                :alt="item.title"
              />
              <div class="home-page__article-copy">
                <h3 class="home-page__article-title">{{ item.title }}</h3>
              </div>
            </RouterLink>
            <p
              v-if="!newsLoading && !news.length"
              class="home-page__news-state"
            >
              {{ t('home.news.placeholder') }}
            </p>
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
      <div
        v-if="supportLoading && !supportSettings"
        class="home-page__support-state"
      >
        <van-loading />
      </div>
      <div v-else-if="supportFailed" class="home-page__support-state">
        <span v-text="t('service.unavailable')"> </span>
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
  &__content {
    display: flex;
    flex-direction: column;
    gap: 20px;
    padding: 12px var(--page-inset) 24px;
  }

  &__carousel {
    aspect-ratio: 1;
    margin: -12px calc(-1 * var(--page-inset)) 0;
    overflow: hidden;
    background: var(--color-recessed);
  }

  &__carousel :deep(.van-swipe) {
    height: 100%;
  }

  &__carousel :deep(.van-swipe__indicators) {
    bottom: 30px;
    padding: 7px 10px;
    background: var(--color-nav);
    border-radius: var(--radius-round);
  }

  &__banner {
    position: relative;
    z-index: 1;
    display: block;
    width: 100%;
    height: 100%;
    object-fit: contain;
  }

  &__banner-state {
    display: grid;
    gap: 12px;
    place-content: center;
    height: 100%;
    padding: 24px;
    color: var(--color-text-2);
  }

  &__banner-placeholder {
    width: 140px;
    max-width: 100%;
  }

  &__features {
    z-index: 2;
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 4px;
    padding: 14px 6px;
    margin: -38px 8px 0;
    background: color-mix(in srgb, var(--color-surface-solid) 92%, transparent);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
    backdrop-filter: blur(22px);
  }

  &__feature {
    display: flex;
    flex-direction: column;
    gap: 7px;
    align-items: center;
    padding: 0 2px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__feature:disabled {
    cursor: default;
    opacity: 0.5;
  }

  &__feature-image {
    display: grid;
    place-items: center;
    width: 38px;
    height: 36px;
    font-size: 23px;
    color: var(--color-text);
  }

  &__feature-label {
    font-size: 12px;
    font-weight: 500;
    overflow-wrap: anywhere;
  }

  &__invite-action,
  &__draw {
    display: grid;
    grid-template-columns: 32px minmax(0, 1fr) 16px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 66px;
    padding: 14px 16px;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__invite-action > .van-icon,
  &__draw > .van-icon {
    font-size: 26px;
  }

  &__invite-action strong,
  &__draw strong {
    display: block;
    font-size: 17px;
    font-weight: 550;
  }

  &__invite-action small,
  &__draw small {
    display: block;
    margin-top: 4px;
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__news-header {
    display: flex;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
  }

  &__news-heading {
    margin: 0;
    font-size: 21px;
    font-weight: 550;
  }

  &__news-more {
    display: flex;
    gap: 6px;
    align-items: center;
    min-height: 44px;
    font-size: 13px;
    color: var(--color-text-2);
  }

  &__news-grid {
    display: grid;
  }

  &__article {
    display: grid;
    grid-template-columns: 80px minmax(0, 1fr);
    gap: 16px;
    align-items: center;
    padding-block: 14px;
    color: var(--color-text);
    border-bottom: 1px solid var(--color-edge);
  }

  &__article-image {
    display: block;
    width: 100%;
    height: 80px;
    object-fit: cover;
    border-radius: var(--radius-icon);
  }

  &__article-title {
    margin: 0;
    font-size: 16px;
    font-weight: 550;
    line-height: 1.5;
    overflow-wrap: anywhere;
  }

  &__news-state,
  &__announcement-state {
    padding: 20px;
    color: var(--color-text-2);
  }

  &__support-sheet {
    padding: 24px var(--page-inset) max(24px, env(safe-area-inset-bottom));
  }

  &__support-title {
    margin: 0 0 20px;
    font-size: 24px;
  }

  &__support-state {
    display: grid;
    gap: 16px;
    padding: 24px;
    text-align: center;
  }

  &__support-hours,
  &__support-empty {
    color: var(--color-text-2);
  }

  &__support-link {
    display: block;
    width: 100%;
    padding: 14px 18px;
    margin-top: 12px;
    color: var(--color-on-primary);
    text-align: center;
    background: var(--color-primary);
    border: 0;
    border-radius: var(--radius-button);
  }

  &__support-link:disabled {
    opacity: 0.5;
  }
}

.home-page__media {
  position: relative;
  height: 100%;
  overflow: hidden;
  isolation: isolate;
}

.home-page__promotions {
  overflow: hidden;
  background: var(--color-recessed);
  border-radius: var(--radius-card);
}

.home-page__draw {
  border-top: 1px solid var(--color-edge);
}
</style>
