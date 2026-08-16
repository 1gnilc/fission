<script setup lang="ts">
import { computed } from 'vue';
import { useI18n } from 'vue-i18n';

import networkImage from '#/assets/images/about-us/5g-network.jpg';
import stageImage from '#/assets/images/about-us/5g-stage.jpg';
import nigeriaImage from '#/assets/images/about-us/nigeria.jpg';
import aiImage from '#/assets/images/about-us/quality-integration-ai.png';
import visionImage from '#/assets/images/about-us/quality-integration-vision.png';
import NavBar from '#/components/nav-bar/index.vue';

const { t } = useI18n();
const title = computed(() => t('aboutUs.title'));

const images = [
  {
    alt: 'aboutUs.images.nigeria',
    height: 600,
    src: nigeriaImage,
    width: 600,
  },
  {
    alt: 'aboutUs.images.stage',
    height: 260,
    src: stageImage,
    width: 588,
  },
  {
    alt: 'aboutUs.images.ai',
    height: 388,
    src: aiImage,
    width: 582,
  },
  {
    alt: 'aboutUs.images.network',
    height: 346,
    src: networkImage,
    width: 710,
  },
  {
    alt: 'aboutUs.images.vision',
    height: 397,
    src: visionImage,
    width: 582,
  },
];
</script>

<template>
  <main class="mobile-page about-us-page">
    <NavBar left-arrow :title="title" />

    <div class="about-us-page__content">
      <section class="about-us-page__introduction">
        <p class="about-us-page__description">
          {{ t('aboutUs.introduction.location') }}
        </p>
        <p class="about-us-page__description">
          {{ t('aboutUs.introduction.mission') }}
        </p>
      </section>

      <section
        class="about-us-page__gallery"
        :aria-label="t('aboutUs.gallery')"
      >
        <img
          v-for="image in images"
          :key="image.src"
          class="about-us-page__image"
          :src="image.src"
          :alt="t(image.alt)"
          :width="image.width"
          :height="image.height"
        />
      </section>
    </div>
  </main>
</template>

<style scoped lang="scss">
.about-us-page {
  background: var(--color-canvas);

  &__content {
    padding-bottom: max(20px, env(safe-area-inset-bottom));
  }

  &__introduction {
    position: relative;
    display: grid;
    gap: 14px;
    padding: 24px 20px 22px 28px;
    background: var(--color-surface-deep);
    border-bottom: 1px solid var(--color-border);

    &::before {
      position: absolute;
      top: 27px;
      bottom: 25px;
      left: 16px;
      width: 3px;
      content: '';
      background: var(--color-primary);
      border-radius: 3px;
    }
  }

  &__description {
    margin: 0;
    font-size: 15px;
    font-weight: 450;
    line-height: 1.7;
    color: var(--color-text);
  }

  &__gallery {
    display: grid;
    gap: 12px;
    padding: 14px 12px 0;
  }

  &__image {
    display: block;
    width: 100%;
    height: auto;
    background: #fff;
    border: 1px solid var(--color-border);
    border-radius: 6px;
    box-shadow: 0 8px 20px
      color-mix(in srgb, var(--color-overlay) 24%, transparent);
  }
}
</style>
