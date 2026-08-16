<script setup lang="ts">
import { computed } from 'vue';
import { useI18n } from 'vue-i18n';
import { onBeforeRouteLeave } from 'vue-router';

import Locale from '#/components/locale/index.vue';
import NavBar from '#/components/nav-bar/index.vue';

import { discardRetainedRegistrationDraft } from '../register/model';

const { t } = useI18n();
const sections = computed(() => [
  {
    body: t('privacyPolicy.sections.collection.body'),
    title: t('privacyPolicy.sections.collection.title'),
  },
  {
    body: t('privacyPolicy.sections.use.body'),
    title: t('privacyPolicy.sections.use.title'),
  },
  {
    body: t('privacyPolicy.sections.security.body'),
    title: t('privacyPolicy.sections.security.title'),
  },
  {
    body: t('privacyPolicy.sections.rights.body'),
    title: t('privacyPolicy.sections.rights.title'),
  },
  {
    body: t('privacyPolicy.sections.contact.body'),
    title: t('privacyPolicy.sections.contact.title'),
  },
]);

onBeforeRouteLeave((to) => {
  if (to.name !== 'register') discardRetainedRegistrationDraft();
});
</script>

<template>
  <main class="mobile-page privacy-policy-page">
    <NavBar :title="t('privacyPolicy.title')" left-arrow>
      <template #right>
        <Locale />
      </template>
    </NavBar>

    <article class="privacy-policy-page__content">
      <header class="privacy-policy-page__header">
        <span class="privacy-policy-page__eyebrow">
          {{ t('privacyPolicy.label') }}
        </span>
        <h1 class="privacy-policy-page__title">
          {{ t('privacyPolicy.title') }}
        </h1>
        <p class="privacy-policy-page__updated">
          {{ t('privacyPolicy.updated') }}
        </p>
      </header>

      <p class="privacy-policy-page__intro">
        {{ t('privacyPolicy.intro') }}
      </p>

      <section
        v-for="section in sections"
        :key="section.title"
        class="privacy-policy-page__section"
      >
        <h2 class="privacy-policy-page__section-title">
          {{ section.title }}
        </h2>
        <p class="privacy-policy-page__section-body">
          {{ section.body }}
        </p>
      </section>
    </article>
  </main>
</template>

<style scoped lang="scss">
.privacy-policy-page {
  min-height: 100dvh;
  background: var(--color-canvas);

  @media (min-width: 600px) {
    &__content {
      padding-right: 20px;
      padding-left: 20px;
    }
  }

  &__content {
    width: min(100%, 680px);
    padding: 28px 16px max(36px, env(safe-area-inset-bottom));
    margin: 0 auto;
  }

  &__header {
    padding: 4px 0 22px;
    border-bottom: 1px solid var(--color-border);
  }

  &__eyebrow {
    display: inline-flex;
    padding: 5px 9px;
    font-size: 11px;
    font-weight: 700;
    line-height: 1.2;
    color: var(--color-primary);
    text-transform: uppercase;
    letter-spacing: 0.08em;
    background: rgb(251 111 48 / 12%);
    border-radius: 6px;
  }

  &__title {
    margin: 14px 0 0;
    font-size: 28px;
    font-weight: 750;
    line-height: 1.2;
    color: var(--color-text);
  }

  &__updated {
    margin: 8px 0 0;
    font-size: 12px;
    line-height: 1.4;
    color: var(--color-text-2);
  }

  &__intro {
    margin: 22px 0 0;
    font-size: 15px;
    line-height: 1.75;
    color: var(--color-text);
  }

  &__section {
    padding: 22px 0;
    border-bottom: 1px solid var(--color-border);
  }

  &__section:last-child {
    border-bottom: 0;
  }

  &__section-title {
    display: flex;
    gap: 10px;
    align-items: center;
    margin: 0;
    font-size: 17px;
    font-weight: 700;
    line-height: 1.35;
    color: var(--color-text);
  }

  &__section-title::before {
    width: 4px;
    height: 20px;
    content: '';
    background: var(--color-primary);
    border-radius: 4px;
  }

  &__section-body {
    margin: 10px 0 0 14px;
    font-size: 14px;
    line-height: 1.75;
    color: var(--color-text-2);
  }
}
</style>
