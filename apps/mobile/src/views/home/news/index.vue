<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

import { featuredNews } from './data';

const { n, t } = useI18n();
</script>

<template>
  <main class="mobile-page news-page">
    <NavBar left-arrow fixed placeholder :title="t('home.news.title')" />

    <article class="news-page__article">
      <header class="news-page__header">
        <h1 class="news-page__title">
          {{ t(featuredNews.titleKey) }}
        </h1>

        <ul class="news-page__meta" :aria-label="t('news.metaLabel')">
          <li class="news-page__meta-item">
            <van-icon name="user-o" aria-hidden="true" />
            <span>
              {{ t('news.byAuthor', { author: featuredNews.author }) }}
            </span>
          </li>
          <li class="news-page__meta-item">
            <van-icon name="clock-o" aria-hidden="true" />
            <time :datetime="featuredNews.publishedAt">
              {{ featuredNews.publishedAt }}
            </time>
          </li>
          <li class="news-page__meta-item">
            <van-icon name="eye-o" aria-hidden="true" />
            <span>
              {{ t('news.views', { count: n(featuredNews.views) }) }}
            </span>
          </li>
        </ul>
      </header>

      <figure class="news-page__media">
        <img
          class="news-page__image"
          :src="featuredNews.image"
          :alt="t(featuredNews.imageAltKey)"
        />
      </figure>

      <!-- Backend-provided rich text is data and is not part of UI localization. -->
      <!-- eslint-disable-next-line vue/no-v-html -->
      <div class="news-page__rich-text" v-html="featuredNews.content"></div>
    </article>
  </main>
</template>

<style scoped lang="scss">
.news-page {
  color: var(--color-text);
  background: var(--color-canvas);

  &__article {
    padding: 26px 18px max(40px, env(safe-area-inset-bottom));
  }

  &__header {
    padding-bottom: 20px;
    border-bottom: 1px solid var(--color-border);
  }

  &__title {
    margin: 0;
    font-size: 26px;
    font-weight: 750;
    line-height: 1.32;
    letter-spacing: 0;
    overflow-wrap: anywhere;
  }

  &__meta {
    display: flex;
    flex-wrap: wrap;
    gap: 9px 16px;
    padding: 0;
    margin: 16px 0 0;
    list-style: none;
  }

  &__meta-item {
    display: inline-flex;
    gap: 6px;
    align-items: center;
    min-width: 0;
    font-size: 13px;
    line-height: 1.4;
    color: var(--color-text-2);

    .van-icon {
      flex: 0 0 auto;
      font-size: 15px;
      color: var(--color-primary);
    }
  }

  &__media {
    aspect-ratio: 1;
    margin: 24px 0 0;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
  }

  &__image {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: contain;
  }

  &__rich-text {
    margin-top: 24px;
    color: var(--color-text-2);
    overflow-wrap: anywhere;

    :deep(p) {
      margin: 0 0 18px;
      font-size: 16px;
      line-height: 1.8;
      white-space: normal !important;
    }

    :deep(strong) {
      font-weight: 700;
      color: var(--color-text);
    }

    :deep(h2) {
      padding-left: 11px;
      margin: 28px 0 10px;
      font-size: 18px;
      font-weight: 700;
      line-height: 1.4;
      color: var(--color-text);
      border-left: 3px solid var(--color-primary);
    }

    :deep(img) {
      display: block;
      width: 100% !important;
      max-width: 100%;
      height: auto !important;
      border-radius: 8px;
    }

    :deep(a) {
      color: var(--color-primary);
      overflow-wrap: anywhere;
    }

    :deep(table) {
      display: block;
      max-width: 100%;
      overflow-x: auto;
    }
  }
}

@media (max-width: 359px) {
  .news-page {
    &__article {
      padding-right: 14px;
      padding-left: 14px;
    }

    &__title {
      font-size: 23px;
    }

    &__rich-text :deep(p) {
      font-size: 15px;
    }
  }
}
</style>
