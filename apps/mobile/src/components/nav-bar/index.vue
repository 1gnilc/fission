<script setup lang="ts">
import { computed, useAttrs, useSlots } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import { navBarProps } from 'vant';

import Locale from '#/components/locale/index.vue';
import { useThemeStore } from '#/stores';

defineOptions({ inheritAttrs: false });

const props = defineProps({
  ...navBarProps,
  fixed: {
    default: true,
    type: Boolean,
  },
  locale: {
    default: false,
    type: Boolean,
  },
  leftArrowFallback: {
    default: '',
    type: String,
  },
  placeholder: {
    default: true,
    type: Boolean,
  },
  safeAreaInsetTop: {
    default: true,
    type: Boolean,
  },
  showTheme: Boolean,
});

const emit = defineEmits<{
  clickLeft: [event: MouseEvent];
  clickRight: [event: MouseEvent];
}>();

const attrs = useAttrs();
const router = useRouter();
const route = useRoute();
const themeStore = useThemeStore();
const tabbarPage = computed(() => Boolean(route.meta.tabbar));
function toggleTheme() {
  themeStore.theme = themeStore.resolvedTheme === 'dark' ? 'light' : 'dark';
}
const slots = useSlots();
const { t } = useI18n();

const navBarBindings = computed(() => {
  const { leftArrowFallback, locale, showTheme, ...bindings } = props;

  return {
    ...bindings,
    ...attrs,
    leftArrow: false,
    ...(tabbarPage.value ? { title: '', border: false } : {}),
  };
});

function onClickLeft(event: MouseEvent) {
  if (props.locale) return;

  emit('clickLeft', event);
  if (!slots.left && props.leftArrow) {
    if (router.options.history.state.back) {
      router.back();
    } else if (props.leftArrowFallback) {
      void router.replace(props.leftArrowFallback);
    } else {
      router.back();
    }
  }
}

function onClickRight(event: MouseEvent) {
  emit('clickRight', event);
}
</script>

<template>
  <van-nav-bar
    v-bind="navBarBindings"
    class="nav-bar"
    :class="{ 'nav-bar--tabbar': tabbarPage }"
    @click-left="onClickLeft"
    @click-right="onClickRight"
  >
    <template v-if="tabbarPage || locale || $slots.left || leftArrow" #left>
      <span v-if="tabbarPage" class="nav-bar__brand">
        <span class="nav-bar__mark" v-text="'qi.'"> </span>
        <span class="nav-bar__brand-name" v-text="t('home.title')"> </span>
      </span>
      <Locale v-else-if="locale" />
      <slot v-else-if="$slots.left" name="left"> </slot>
      <button
        v-else
        class="nav-bar__back"
        type="button"
        :aria-label="t('navigation.back')"
        @click.stop="onClickLeft"
      >
        <van-icon name="arrow-left" aria-hidden="true" />
      </button>
    </template>
    <template v-if="$slots.title && !tabbarPage" #title>
      <slot name="title"> </slot>
    </template>
    <template v-if="tabbarPage || showTheme || $slots.right" #right>
      <div
        v-if="tabbarPage || showTheme"
        :class="{ 'nav-bar__tools': tabbarPage }"
      >
        <button
          class="nav-bar__tool"
          type="button"
          :aria-label="
            t(
              themeStore.resolvedTheme === 'dark'
                ? 'theme.light'
                : 'theme.dark',
            )
          "
          @click.stop="toggleTheme"
        >
          <svg
            width="20"
            height="20"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="1.6"
            stroke-linecap="round"
            aria-hidden="true"
          >
            <template v-if="themeStore.resolvedTheme === 'dark'">
              <circle cx="12" cy="12" r="4" />
              <path
                d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.4 1.4m11.2 11.2L19 19M5 19l1.4-1.4M17.6 6.4 19 5"
              />
            </template>
            <path
              v-else
              d="M20.5 14A8.6 8.6 0 0 1 10 3.5 8.6 8.6 0 1 0 20.5 14Z"
            />
          </svg>
        </button>
        <template v-if="tabbarPage">
          <Locale />
          <button
            class="nav-bar__tool"
            type="button"
            :aria-label="t('service.title')"
            @click.stop="router.push({ name: 'service' })"
          >
            <van-icon name="service-o" aria-hidden="true" />
          </button>
        </template>
      </div>
      <slot v-if="!tabbarPage" name="right"> </slot>
    </template>
  </van-nav-bar>
</template>

<style scoped lang="scss">
.nav-bar :deep(.van-nav-bar--fixed),
.nav-bar.van-nav-bar--fixed {
  left: 50%;
  width: 100%;
  max-width: var(--mobile-page-width);
  transform: translateX(-50%);
}

.nav-bar__back {
  display: grid;
  place-items: center;
  width: 48px;
  height: 44px;
  padding: 0;
  margin-left: calc(0px - var(--van-padding-md));
  font-size: var(--van-nav-bar-arrow-size);
  color: var(--van-nav-bar-icon-color);
  cursor: pointer;
  background: transparent;
  border: 0;

  &:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }
}

.nav-bar {
  --van-nav-bar-title-text-color: var(--color-text);
  --van-nav-bar-background: color-mix(
    in srgb,
    var(--color-canvas) 84%,
    transparent
  );
  --van-nav-bar-border-color: transparent;

  &--tabbar {
    --van-nav-bar-height: 60px;
  }

  &__brand {
    display: flex;
    gap: 8px;
    align-items: center;
    font-size: 11px;
    font-weight: 600;
    line-height: 1.2;
    color: var(--color-text);
    text-align: left;
  }

  &__mark {
    font-size: 31px;
    font-weight: 700;
    letter-spacing: -0.04em;
  }

  &__tools {
    display: flex;
    align-items: center;
    background: color-mix(in srgb, var(--color-surface) 38%, transparent);
    border: 1px solid var(--color-edge);
    border-radius: var(--radius-round);
  }

  &__tool {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    font-size: 19px;
    color: var(--color-text);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: var(--radius-round);
  }
}

.nav-bar__brand-name {
  width: 62px;
  white-space: normal;
}

.nav-bar :deep(.van-nav-bar),
.nav-bar.van-nav-bar {
  backdrop-filter: blur(18px);
}
</style>
