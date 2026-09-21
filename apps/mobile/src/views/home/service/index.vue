<script setup lang="ts">
import type { ContentApi } from '#/api/core';

import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { getCustomerSupportSettings } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

const { t } = useI18n();

const settings = ref<ContentApi.CustomerSupportSettings | null>(null);
const loading = ref(true);
const refreshing = ref(false);
const loadFailed = ref(false);

const serviceLinks = computed(() => [
  {
    href: settings.value?.telegramSupportLink ?? null,
    icon: 'service-o',
    title: 'service.onlineServices',
  },
  {
    href: settings.value?.telegramBotLink ?? null,
    icon: 'smile-comment-o',
    title: 'service.telegramBot',
  },
  {
    href: settings.value?.telegramChannelLink ?? null,
    icon: 'guide-o',
    title: 'service.officialChannel',
  },
]);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  settings.value = null;
  try {
    settings.value = await getCustomerSupportSettings();
  } catch {
    loadFailed.value = true;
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
  <main class="mobile-page service-page">
    <NavBar left-arrow fixed placeholder :title="t('service.title')" />

    <van-pull-refresh
      v-model="refreshing"
      :pulling-text="t('service.pull')"
      :loosing-text="t('service.release')"
      :loading-text="t('service.refreshing')"
      @refresh="refresh"
    >
      <div class="service-page__content" :aria-busy="loading">
        <header class="service-page__hero">
          <span class="service-page__brand" aria-hidden="true">qi.</span>
          <h1 class="service-page__heading">{{ t('home.title') }}</h1>
        </header>

        <div v-if="loadFailed" class="service-page__error">
          <span>{{ t('service.unavailable') }}</span>
          <van-button size="small" plain @click="load">
            {{ t('service.retry') }}
          </van-button>
        </div>
        <template v-else>
          <nav
            class="service-page__links"
            :aria-label="t('service.linksLabel')"
          >
            <template v-for="item in serviceLinks" :key="item.title">
              <a
                v-if="item.href"
                class="service-page__link"
                :href="item.href"
                target="_blank"
                rel="noopener noreferrer"
              >
                <span class="service-page__link-icon">
                  <van-icon :name="item.icon" aria-hidden="true" />
                </span>
                <span class="service-page__link-title">{{
                  t(item.title)
                }}</span>
                <van-icon
                  class="service-page__link-arrow"
                  name="arrow"
                  aria-hidden="true"
                />
              </a>
              <button v-else class="service-page__link" type="button" disabled>
                <span class="service-page__link-icon">
                  <van-icon :name="item.icon" aria-hidden="true" />
                </span>
                <span class="service-page__link-title">{{
                  t(item.title)
                }}</span>
                <van-icon
                  class="service-page__link-arrow"
                  name="arrow"
                  aria-hidden="true"
                />
              </button>
            </template>
          </nav>

          <div class="service-page__hours">
            <van-icon name="clock-o" aria-hidden="true" />
            <span>{{
              t('service.workingHoursValue', { hours: settings?.supportHours })
            }}</span>
          </div>

          <section
            class="service-page__notice"
            aria-labelledby="service-notice-title"
          >
            <header class="service-page__notice-header">
              <span class="service-page__notice-icon">
                <van-icon name="info-o" aria-hidden="true" />
              </span>
              <h2 id="service-notice-title" class="service-page__notice-title">
                {{ t('service.noticeTitle') }}
              </h2>
            </header>
            <p>
              {{
                t('service.availabilityValue', {
                  hours: settings?.supportHours,
                })
              }}
            </p>
            <p>{{ t('service.contactHint') }}</p>
            <p>{{ t('service.botHint') }}</p>
          </section>
        </template>
      </div>
    </van-pull-refresh>
  </main>
</template>

<style scoped lang="scss">
.service-page {
  &__content {
    display: grid;
    gap: 24px;
    padding: 24px var(--page-inset) max(28px, env(safe-area-inset-bottom));
  }

  &__hero {
    display: flex;
    gap: 16px;
    align-items: center;
    padding: 12px 0 16px;
  }

  &__brand {
    flex: none;
    font-size: 48px;
    font-weight: 650;
    line-height: 1;
    letter-spacing: -0.04em;
  }

  &__heading {
    max-width: 12ch;
    margin: 0;
    font-size: 24px;
    font-weight: 550;
    line-height: 1.2;
  }

  &__links {
    overflow: hidden;
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
  }

  &__link {
    display: grid;
    grid-template-columns: 44px minmax(0, 1fr) 18px;
    gap: 14px;
    align-items: center;
    width: 100%;
    min-height: 84px;
    padding: 18px 16px;
    font: inherit;
    color: var(--color-text);
    text-align: left;
    text-decoration: none;
    background: transparent;
    border: 0;
    transition: background-color var(--motion-duration) ease;

    & + & {
      border-top: 1px solid var(--color-edge);
    }

    &:active {
      background: var(--color-surface-soft);
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: -3px;
    }

    &:disabled {
      cursor: not-allowed;
      opacity: 0.5;
    }
  }

  &__link-icon {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    font-size: 27px;
    color: var(--color-text);
    background: var(--color-recessed);
    border-radius: var(--radius-icon);
  }

  &__link-title {
    min-width: 0;
    font-size: 16px;
    font-weight: 550;
    line-height: 1.45;
    overflow-wrap: anywhere;
  }

  &__link-arrow {
    font-size: 18px;
    color: var(--color-text-2);
  }

  &__error {
    display: grid;
    gap: 12px;
    place-items: center;
    min-height: 180px;
    color: var(--color-text-2);
    text-align: center;
  }

  &__hours {
    display: flex;
    gap: 10px;
    align-items: center;
    font-size: 14px;
    line-height: 1.5;
    color: var(--color-text-2);

    .van-icon {
      flex: none;
      font-size: 20px;
    }
  }

  &__notice {
    padding-top: 24px;
    color: var(--color-text-2);
    border-top: 1px solid var(--color-border);

    p {
      margin: 12px 0 0;
      font-size: 14px;
      line-height: 1.65;
    }
  }

  &__notice-header {
    display: flex;
    gap: 10px;
    align-items: center;
  }

  &__notice-icon {
    display: flex;
    font-size: 20px;
    color: var(--color-text-2);
  }

  &__notice-title {
    margin: 0;
    font-size: 18px;
    font-weight: 550;
    line-height: 1.35;
    color: var(--color-text);
  }
}
</style>
