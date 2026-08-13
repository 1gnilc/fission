<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import NavBar from '#/components/nav-bar/index.vue';

import { newsItems } from './data';

const { n, t } = useI18n();
</script>

<template>
  <main class="mobile-page news-list-page">
    <NavBar left-arrow fixed placeholder :title="t('home.news.title')" />

    <section
      class="news-list-page__content"
      aria-labelledby="news-list-heading"
    >
      <h1 id="news-list-heading" class="news-list-page__heading">
        {{ t('news.listLabel') }}
      </h1>

      <div class="news-list-page__list">
        <RouterLink
          v-for="item in newsItems"
          :key="item.titleKey"
          class="news-list-page__item"
          :to="{ name: 'news' }"
          :aria-label="t(item.titleKey)"
        >
          <span class="news-list-page__media">
            <img
              class="news-list-page__image"
              :src="item.image"
              :alt="t(item.titleKey)"
            />
          </span>

          <span class="news-list-page__copy">
            <span class="news-list-page__title">
              {{ t(item.titleKey) }}
            </span>
            <span class="news-list-page__meta">
              <time :datetime="item.publishedAt">
                {{ item.publishedAt }}
              </time>
              <span class="news-list-page__views">
                <van-icon name="eye-o" aria-hidden="true" />
                {{ t('news.views', { count: n(item.views) }) }}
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
    </section>
  </main>
</template>

<style scoped lang="scss">
.news-list-page {
  color: var(--color-text);
  background: var(--color-canvas);

  &__content {
    padding: 22px 16px max(36px, env(safe-area-inset-bottom));
  }

  &__heading {
    margin: 0 0 14px;
    font-size: 20px;
    font-weight: 700;
    line-height: 1.4;
    letter-spacing: 0;
  }

  &__list {
    border-top: 1px solid var(--color-border);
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
