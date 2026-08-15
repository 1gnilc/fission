<script setup lang="ts">
import type { ContentApi } from '#/api/core';

import { onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute } from 'vue-router';

import { formatDateTime } from '@vben/utils';

import { getEnabledNewsDetail } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

import { formatViewCount, getBusinessCode } from './data';

const NEWS_UNAVAILABLE_CODE = 10_002;

const { locale, t } = useI18n();
const route = useRoute();
const article = ref<ContentApi.NewsDetail | null>(null);
const loading = ref(true);
const refreshing = ref(false);
const unavailable = ref(false);
const loadFailed = ref(false);

async function load() {
  loading.value = true;
  unavailable.value = false;
  loadFailed.value = false;
  article.value = null;
  const routeId = route.params.id;
  const newsId = Array.isArray(routeId) ? routeId[0] : routeId;
  if (!newsId) {
    unavailable.value = true;
    loading.value = false;
    refreshing.value = false;
    return;
  }
  try {
    article.value = await getEnabledNewsDetail(newsId);
  } catch (error) {
    unavailable.value = getBusinessCode(error) === NEWS_UNAVAILABLE_CODE;
    loadFailed.value = !unavailable.value;
  } finally {
    loading.value = false;
    refreshing.value = false;
  }
}

function refresh() {
  refreshing.value = true;
  void load();
}

onMounted(load);
</script>

<template>
  <main class="mobile-page news-page">
    <NavBar left-arrow fixed placeholder :title="t('home.news.title')" />

    <van-pull-refresh
      v-model="refreshing"
      :pulling-text="t('news.pull')"
      :loosing-text="t('news.release')"
      :loading-text="t('news.refreshing')"
      @refresh="refresh"
    >
      <div v-if="loading" class="news-page__state" aria-busy="true">
        <van-loading size="28" />
        <span>{{ t('news.loading') }}</span>
      </div>
      <div v-else-if="unavailable" class="news-page__state">
        <van-icon name="warning-o" size="34" aria-hidden="true" />
        <span>{{ t('news.unavailable') }}</span>
      </div>
      <div v-else-if="loadFailed" class="news-page__state">
        <van-icon name="replay" size="34" aria-hidden="true" />
        <span>{{ t('news.loadFailed') }}</span>
        <van-button size="small" plain @click="load">
          {{ t('news.retry') }}
        </van-button>
      </div>
      <article v-else-if="article" class="news-page__article">
        <header class="news-page__header">
          <h1 class="news-page__title">{{ article.title }}</h1>

          <ul class="news-page__meta" :aria-label="t('news.metaLabel')">
            <li class="news-page__meta-item">
              <van-icon name="user-o" aria-hidden="true" />
              <span>{{ t('news.byAuthor', { author: article.author }) }}</span>
            </li>
            <li class="news-page__meta-item">
              <van-icon name="clock-o" aria-hidden="true" />
              <time :datetime="article.publicationTime">
                {{ formatDateTime(article.publicationTime) }}
              </time>
            </li>
            <li class="news-page__meta-item">
              <van-icon name="eye-o" aria-hidden="true" />
              <span>
                {{
                  t('news.views', {
                    count: formatViewCount(article.viewCount, locale),
                  })
                }}
              </span>
            </li>
          </ul>
        </header>

        <figure class="news-page__media">
          <img
            class="news-page__image"
            :src="article.coverImageUrl"
            :alt="article.title"
          />
        </figure>

        <!-- Backend validates this HTML and supplies only Managed Image URLs. -->
        <!-- eslint-disable-next-line vue/no-v-html -->
        <div class="news-page__rich-text" v-html="article.body"></div>
      </article>
    </van-pull-refresh>
  </main>
</template>

<style scoped lang="scss">
.news-page {
  min-height: 100dvh;
  color: var(--color-text);
  background: var(--color-canvas);

  &__state {
    display: grid;
    gap: 14px;
    place-items: center;
    min-height: calc(100dvh - 46px);
    padding: 24px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__article {
    min-height: calc(100dvh - 46px);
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

    :deep(h1),
    :deep(h2),
    :deep(h3),
    :deep(h4) {
      margin: 28px 0 10px;
      font-size: 18px;
      font-weight: 700;
      line-height: 1.4;
      color: var(--color-text);
    }

    :deep(img) {
      display: block;
      width: 100%;
      max-width: 100%;
      height: auto;
      border-radius: 8px;
    }

    :deep(a) {
      color: var(--color-primary);
      overflow-wrap: anywhere;
    }

    :deep(pre) {
      max-width: 100%;
      padding: 12px;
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
