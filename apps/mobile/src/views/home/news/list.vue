<script setup lang="ts">
import type { ContentApi } from '#/api/core';

import { ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { formatDateTime } from '@vben/utils';

import { getEnabledNewsPage } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

import { formatViewCount } from './data';

const PAGE_SIZE = 10;

const { locale, t } = useI18n();
const items = ref<ContentApi.NewsSummary[]>([]);
const currentPage = ref(1);
const loading = ref(false);
const requestPending = ref(false);
const refreshing = ref(false);
const finished = ref(false);
const loadError = ref(false);
const refreshFailed = ref(false);
const initialFailed = ref(false);

async function loadPage(replace: boolean) {
  if (requestPending.value) return;
  requestPending.value = true;
  loading.value = true;
  loadError.value = false;
  if (replace) initialFailed.value = false;
  try {
    const page = await getEnabledNewsPage({
      currentPage: replace ? 1 : currentPage.value,
      pageSize: PAGE_SIZE,
    });
    items.value = replace ? page.list : [...items.value, ...page.list];
    currentPage.value = page.currentPage + 1;
    finished.value = page.currentPage >= page.totalPage;
    if (replace) refreshFailed.value = false;
  } catch {
    if (items.value.length === 0) initialFailed.value = true;
    else if (replace) refreshFailed.value = true;
    else loadError.value = true;
  } finally {
    requestPending.value = false;
    loading.value = false;
    refreshing.value = false;
  }
}

function onLoad() {
  if (!requestPending.value && !refreshing.value && !finished.value) {
    void loadPage(false);
  }
}

function onRefresh() {
  if (requestPending.value) {
    refreshing.value = false;
    return;
  }
  refreshing.value = true;
  void loadPage(true);
}

function retryInitial() {
  void loadPage(true);
}

function retryRefresh() {
  void loadPage(true);
}
</script>

<template>
  <main class="mobile-page news-list-page">
    <NavBar left-arrow fixed placeholder :title="t('home.news.title')" />

    <van-pull-refresh
      v-model="refreshing"
      :pulling-text="t('news.pull')"
      :loosing-text="t('news.release')"
      :loading-text="t('news.refreshing')"
      @refresh="onRefresh"
    >
      <section
        class="news-list-page__content"
        aria-labelledby="news-list-heading"
      >
        <h1 id="news-list-heading" class="news-list-page__heading">
          {{ t('news.listLabel') }}
        </h1>

        <div v-if="initialFailed" class="news-list-page__state">
          <van-icon name="warning-o" size="32" aria-hidden="true" />
          <span>{{ t('news.loadFailed') }}</span>
          <van-button size="small" plain @click="retryInitial">
            {{ t('news.retry') }}
          </van-button>
        </div>
        <van-empty
          v-else-if="finished && items.length === 0"
          :description="t('news.empty')"
        />
        <van-list
          v-else
          v-model:loading="loading"
          v-model:error="loadError"
          :finished="finished"
          :error-text="t('news.loadMoreFailed')"
          :finished-text="
            items.length > 0 && !loadError && !refreshFailed
              ? t('news.finished')
              : ''
          "
          :loading-text="t('news.loading')"
          @load="onLoad"
        >
          <div class="news-list-page__list">
            <RouterLink
              v-for="item in items"
              :key="item.id"
              class="news-list-page__item"
              :to="{ name: 'news', params: { id: item.id } }"
              :aria-label="item.title"
            >
              <span class="news-list-page__media">
                <img
                  class="news-list-page__image"
                  :src="item.coverImageUrl"
                  :alt="item.title"
                />
              </span>

              <span class="news-list-page__copy">
                <span class="news-list-page__title">{{ item.title }}</span>
                <span class="news-list-page__meta">
                  <time :datetime="item.publicationTime">
                    {{ formatDateTime(item.publicationTime) }}
                  </time>
                  <span class="news-list-page__views">
                    <van-icon name="eye-o" aria-hidden="true" />
                    {{
                      t('news.views', {
                        count: formatViewCount(item.viewCount, locale),
                      })
                    }}
                  </span>
                </span>
              </span>

              <van-icon
                class="news-list-page__arrow"
                name="arrow"
                aria-hidden="true"
              />
            </RouterLink>
          </div>
        </van-list>
        <div
          v-if="refreshFailed"
          class="news-list-page__refresh-error"
          aria-live="polite"
        >
          <span>{{ t('news.loadMoreFailed') }}</span>
          <van-button
            class="news-list-page__refresh-retry"
            size="small"
            plain
            @click="retryRefresh"
          >
            {{ t('news.retry') }}
          </van-button>
        </div>
      </section>
    </van-pull-refresh>
  </main>
</template>

<style scoped lang="scss">
.news-list-page {
  min-height: 100dvh;
  color: var(--color-text);
  background: var(--color-canvas);

  &__content {
    min-height: calc(100dvh - 46px);
    padding: 22px 16px max(36px, env(safe-area-inset-bottom));
  }

  &__heading {
    margin: 0 0 14px;
    font-size: 20px;
    font-weight: 700;
    line-height: 1.4;
    letter-spacing: 0;
  }

  &__state {
    display: grid;
    gap: 12px;
    place-items: center;
    min-height: 280px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__list {
    border-top: 1px solid var(--color-border);
  }

  &__refresh-error {
    display: flex;
    gap: 10px;
    align-items: center;
    justify-content: center;
    padding-top: 20px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__item {
    display: grid;
    grid-template-columns: 112px minmax(0, 1fr) 16px;
    gap: 12px;
    align-items: center;
    min-height: 108px;
    padding: 14px 0;
    color: inherit;
    text-decoration: none;
    border-bottom: 1px solid var(--color-border);
  }

  &__item:active {
    background: var(--color-surface-alt);
  }

  &__item:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 3px;
  }

  &__media {
    aspect-ratio: 4 / 3;
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 6px;
  }

  &__image {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  &__copy {
    display: grid;
    align-self: stretch;
    min-width: 0;
  }

  &__title {
    display: -webkit-box;
    align-self: start;
    overflow: hidden;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 3;
    font-size: 15px;
    font-weight: 700;
    line-height: 1.42;
    overflow-wrap: anywhere;
  }

  &__meta {
    display: flex;
    flex-wrap: wrap;
    gap: 4px 10px;
    align-self: end;
    justify-content: space-between;
    min-width: 0;
    margin-top: 8px;
    font-size: 12px;
    line-height: 1.35;
    color: var(--color-text-2);
  }

  &__views {
    display: inline-flex;
    gap: 4px;
    align-items: center;
  }

  &__arrow {
    font-size: 16px;
    color: var(--color-text-3);
  }
}

@media (max-width: 359px) {
  .news-list-page {
    &__content {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__item {
      grid-template-columns: 96px minmax(0, 1fr) 14px;
      gap: 10px;
    }

    &__title {
      font-size: 14px;
    }
  }
}
</style>
