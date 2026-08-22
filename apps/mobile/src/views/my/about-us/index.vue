<script setup lang="ts">
import type { ContentApi } from '#/api/core';

import { computed, onMounted, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { getCurrentAboutUsContent } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

const { t } = useI18n();
const title = computed(() => t('aboutUs.title'));
const content = ref<ContentApi.AboutUsContent | null>(null);
const loading = ref(true);
const loadFailed = ref(false);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  content.value = null;
  try {
    content.value = await getCurrentAboutUsContent();
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

onMounted(load);
</script>

<template>
  <main class="mobile-page about-us-page">
    <NavBar left-arrow :title="title" />

    <div v-if="loading" class="about-us-page__state" aria-busy="true">
      <van-loading size="28" />
    </div>
    <div v-else-if="loadFailed" class="about-us-page__state" role="alert">
      <van-icon name="replay" size="34" aria-hidden="true" />
      <span>{{ t('aboutUs.loadFailed') }}</span>
      <van-button size="small" plain @click="load">
        {{ t('aboutUs.retry') }}
      </van-button>
    </div>
    <article v-else-if="content" class="about-us-page__content">
      <!-- 后端已校验 HTML，并且只提供托管图片 URL。 -->
      <!-- eslint-disable-next-line vue/no-v-html -->
      <div class="about-us-page__rich-text" v-html="content.body"></div>
    </article>
    <div v-else class="about-us-page__state">
      <van-empty :description="t('aboutUs.empty')" />
    </div>
  </main>
</template>

<style scoped lang="scss">
.about-us-page {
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

  &__content {
    min-height: calc(100dvh - 46px);
    padding: 24px 18px max(40px, env(safe-area-inset-bottom));
  }
}

@media (max-width: 359px) {
  .about-us-page {
    &__content {
      padding-right: 14px;
      padding-left: 14px;
    }
  }
}
</style>
