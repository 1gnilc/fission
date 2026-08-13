<script setup lang="ts">
import { useI18n } from 'vue-i18n';

import serviceImage from '#/assets/icon/service.png';
import logoImage from '#/assets/images/logo/logo-alt.png';
import NavBar from '#/components/nav-bar/index.vue';

const { t } = useI18n();

const serviceLinks = [
  {
    href: 'https://t.me/Novum009',
    image: serviceImage,
    title: 'service.onlineServices',
  },
  {
    href: 'https://t.me/+s_7q7ZCmhQdmZGZk',
    image: logoImage,
    title: 'service.officialChannel',
  },
];
</script>

<template>
  <main class="mobile-page service-page">
    <NavBar left-arrow fixed placeholder :title="t('service.title')" />

    <div class="service-page__content">
      <header class="service-page__hero">
        <img
          class="service-page__brand"
          :src="logoImage"
          :alt="t('service.brandAlt')"
        />
      </header>

      <nav class="service-page__links" :aria-label="t('service.linksLabel')">
        <a
          v-for="item in serviceLinks"
          :key="item.title"
          class="service-page__link"
          :href="item.href"
          target="_blank"
          rel="noopener noreferrer"
        >
          <span class="service-page__link-icon">
            <img :src="item.image" alt="" />
          </span>
          <span class="service-page__link-title">{{ t(item.title) }}</span>
          <van-icon
            class="service-page__link-arrow"
            name="arrow"
            aria-hidden="true"
          />
        </a>
      </nav>

      <div class="service-page__hours">
        <van-icon name="clock-o" aria-hidden="true" />
        <span>{{ t('service.workingHours') }}</span>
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
        <p>{{ t('service.availability') }}</p>
        <p>{{ t('service.contactHint') }}</p>
      </section>
    </div>
  </main>
</template>

<style scoped lang="scss">
.service-page {
  min-height: 100dvh;
  background: var(--color-canvas);

  &__content {
    display: grid;
    gap: 16px;
    padding: 18px 16px max(28px, env(safe-area-inset-bottom));
  }

  &__hero {
    display: grid;
    place-items: center;
    min-height: 190px;
  }

  &__brand {
    display: block;
    width: 164px;
    height: 164px;
    object-fit: contain;
    filter: drop-shadow(var(--service-brand-shadow));
  }

  &__links {
    overflow: hidden;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;
    box-shadow: var(--service-card-shadow);
  }

  &__link {
    display: grid;
    grid-template-columns: 42px minmax(0, 1fr) 20px;
    gap: 12px;
    align-items: center;
    min-height: 68px;
    padding: 10px 14px;
    color: var(--color-text);
    text-decoration: none;
    transition: background-color 160ms ease;

    & + & {
      border-top: 1px solid var(--color-border);
    }

    &:active {
      background: var(--color-surface-alt);
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: -3px;
    }
  }

  &__link-icon {
    display: grid;
    place-items: center;
    width: 42px;
    height: 42px;
    overflow: hidden;
    background: var(--service-icon-background);
    border-radius: 8px;

    img {
      display: block;
      width: 34px;
      height: 34px;
      object-fit: contain;
      border-radius: 6px;
    }
  }

  &__link-title {
    min-width: 0;
    font-size: 16px;
    font-weight: 650;
    line-height: 1.35;
    overflow-wrap: anywhere;
  }

  &__link-arrow {
    font-size: 18px;
    color: var(--color-text-2);
  }

  &__hours {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: center;
    min-height: 46px;
    padding: 10px 18px;
    font-size: 15px;
    font-weight: 650;
    line-height: 1.4;
    color: var(--service-hours-text);
    text-align: center;
    background: var(--service-hours-background);
    border: 1px solid var(--service-hours-border);
    border-radius: var(--radius-round);
    box-shadow: var(--service-card-shadow);

    .van-icon {
      flex: 0 0 auto;
      font-size: 19px;
      color: var(--service-accent);
    }
  }

  &__notice {
    padding: 18px;
    color: var(--service-notice-text);
    background: var(--service-notice-background);
    border: 1px solid var(--service-notice-border);
    border-left: 3px solid var(--service-accent);
    border-radius: 8px;
    box-shadow: var(--service-card-shadow);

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
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 30px;
    height: 30px;
    font-size: 18px;
    color: var(--service-accent-contrast);
    background: var(--service-accent);
    border-radius: 50%;
  }

  &__notice-title {
    margin: 0;
    font-size: 17px;
    font-weight: 650;
    line-height: 1.35;
    color: var(--service-notice-title);
  }
}

@media (max-width: 359px) {
  .service-page {
    &__content {
      padding-right: 12px;
      padding-left: 12px;
    }

    &__hero {
      min-height: 164px;
    }

    &__brand {
      width: 142px;
      height: 142px;
    }

    &__link {
      grid-template-columns: 38px minmax(0, 1fr) 18px;
      gap: 10px;
      padding-right: 12px;
      padding-left: 12px;
    }

    &__link-icon {
      width: 38px;
      height: 38px;
    }

    &__link-title,
    &__hours {
      font-size: 14px;
    }
  }
}
</style>

<style lang="scss">
.mobile-layout:has(.service-page) {
  --service-accent: #8cde4c;
  --service-accent-contrast: #173521;
  --service-brand-shadow: 0 18px 24px rgb(0 0 0 / 20%);
  --service-card-shadow: 0 12px 28px rgb(3 17 27 / 18%);
  --service-hours-background: #244d3d;
  --service-hours-border: #3e7457;
  --service-hours-text: #edf8ef;
  --service-icon-background: #405472;
  --service-notice-background: #2b3f5b;
  --service-notice-border: rgb(255 255 255 / 10%);
  --service-notice-text: #dce7ea;
  --service-notice-title: #fff;

  background: var(--color-canvas);
}

:root.van-theme-light .mobile-layout:has(.service-page) {
  --service-accent: #4c963a;
  --service-accent-contrast: #fff;
  --service-brand-shadow: 0 16px 24px rgb(29 68 81 / 12%);
  --service-card-shadow: 0 10px 24px rgb(27 59 72 / 10%);
  --service-hours-background: #dff0de;
  --service-hours-border: #b6d7b4;
  --service-hours-text: #24552e;
  --service-icon-background: #eef4f2;
  --service-notice-background: #edf4f3;
  --service-notice-border: #cfdddc;
  --service-notice-text: #3f5660;
  --service-notice-title: #173140;
}
</style>
