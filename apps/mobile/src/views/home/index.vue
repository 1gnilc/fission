<script setup lang="ts">
import { ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import Service from '#/assets/icon/service.png';
import bannerOneImage from '#/assets/images/banner/1.jpg';
import bannerTwoImage from '#/assets/images/banner/2.jpg';
import bannerThreeImage from '#/assets/images/banner/3.jpg';
import bannerFourImage from '#/assets/images/banner/4.png';
import Logo from '#/assets/images/logo/logo.png';
import appDownloadImage from '#/assets/images/nav/app-download.png';
import channelImage from '#/assets/images/nav/channel.png';
import inviteImage from '#/assets/images/nav/invite.png';
import rechargeImage from '#/assets/images/nav/recharge.png';
import serviceImage from '#/assets/images/nav/service.png';
import withdrawalImage from '#/assets/images/nav/withdraw.png';
import NavBar from '#/components/nav-bar/index.vue';
import NoticeDialog from '#/views/components/notice/index.vue';
import { newsItems } from '#/views/home/news/data';

const { t } = useI18n();
const router = useRouter();
const noticeOpen = ref(true);
const noticeContent = [
  '<p><span style="color: rgb(192, 0, 0);"><strong>Welcome to Novum!<br><br>Please join our official channel to learn more about earning opportunities and exclusive benefits:<br><br><a href="https://t.me/+s_7q7ZCmhQdmZGZk" target="_self">https://t.me/+s_7q7ZCmhQdmZGZk</a></strong><br><br><strong>Customer service Telegram:&nbsp;<a href="https://t.me/Novum009" target="_self">https://t.me/Novum009</a><br></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"></span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p>',
  '<p><span style="text-wrap-mode: nowrap;"></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">VIP1: Deposit 3,000 Naira, earn 1,150 Naira daily.</span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">VIP2: Deposit 10,000 Naira, earn 3,333 Naira daily.</span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">VIP3: Deposit 30,000 Naira, earn 11,111 Naira daily.</span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"><br></span></strong></span></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;">The final interpretation right belongs to this company.</span></strong></span></p>',
  '<p style="white-space: normal;"><br></p>',
  '<p><span style="text-wrap-mode: nowrap;"></span><br></p>',
  '<p style="white-space: normal;"><span style="color: rgb(0, 176, 240);"><strong><span style="text-wrap-mode: nowrap;"></span></strong></span><br></p>',
  '<p style="white-space: normal;"><strong style="color: rgb(0, 176, 240); white-space: normal;"></strong><br></p>',
].join('');

const bannerImages = [
  bannerOneImage,
  bannerTwoImage,
  bannerThreeImage,
  bannerFourImage,
];

function openService() {
  return router.push({ name: 'service' });
}

function openInvite() {
  return router.push({ name: 'invite' });
}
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

    <div class="home-page__content">
      <section class="home-page__carousel" :aria-label="t('home.carousel')">
        <van-swipe
          :autoplay="3000"
          indicator-color="var(--color-accent)"
          lazy-render
        >
          <van-swipe-item v-for="(image, index) in bannerImages" :key="image">
            <img
              class="home-page__banner"
              :src="image"
              :alt="t('home.bannerAlt', { number: index + 1 })"
            />
          </van-swipe-item>
        </van-swipe>
      </section>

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
        <div class="home-page__feature">
          <img class="home-page__feature-image" :src="rechargeImage" alt="" />
          <span class="home-page__feature-label">
            {{ t('home.features.recharge') }}
          </span>
        </div>
        <div class="home-page__feature">
          <img class="home-page__feature-image" :src="withdrawalImage" alt="" />
          <span class="home-page__feature-label">
            {{ t('home.features.withdrawal') }}
          </span>
        </div>
        <div class="home-page__feature">
          <img class="home-page__feature-image" :src="serviceImage" alt="" />
          <span class="home-page__feature-label">
            {{ t('home.features.service') }}
          </span>
        </div>
        <div class="home-page__feature">
          <img class="home-page__feature-image" :src="channelImage" alt="" />
          <span class="home-page__feature-label">
            {{ t('home.features.channel') }}
          </span>
        </div>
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
          <RouterLink class="home-page__news-more" :to="{ name: 'news-list' }">
            <span>{{ t('home.news.more') }}</span>
            <van-icon name="arrow" aria-hidden="true" />
          </RouterLink>
        </header>

        <div class="home-page__news-grid">
          <RouterLink
            v-for="item in newsItems"
            :key="item.titleKey"
            class="home-page__article"
            :to="{ name: 'news' }"
            :aria-label="t(item.titleKey)"
          >
            <img
              class="home-page__article-image"
              :src="item.image"
              :alt="t(item.titleKey)"
            />
            <div class="home-page__article-copy">
              <h3 class="home-page__article-title">
                {{ t(item.titleKey) }}
              </h3>
            </div>
          </RouterLink>
        </div>
      </section>
    </div>

    <NoticeDialog
      v-model="noticeOpen"
      :title="t('home.notice.title')"
      :content="noticeContent"
      :confirm-text="t('home.notice.confirm')"
    />
  </main>
</template>

<style scoped lang="scss">
.home-page {
  padding-bottom: 10px;

  &__logo {
    display: block;
    width: 110px;
    height: 28px;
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
  &__banner-action {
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
  &__banner-action:focus-visible {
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

  &__article {
    display: block;
    min-width: 0;
    overflow: hidden;
    color: var(--color-text);
    text-decoration: none;
    background: var(--color-canvas);
    border-radius: 4px;
  }

  &__news-more:focus-visible,
  &__article:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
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
  }
}

@media (max-width: 359px) {
  .home-page__feature-label {
    font-size: 14px;
  }
}
</style>
