<script setup lang="ts">
import { computed, useAttrs, useSlots } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { navBarProps } from 'vant';

import Locale from '#/components/locale/index.vue';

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
});

const emit = defineEmits<{
  clickLeft: [event: MouseEvent];
  clickRight: [event: MouseEvent];
}>();

const attrs = useAttrs();
const router = useRouter();
const slots = useSlots();
const { t } = useI18n();

const navBarBindings = computed(() => {
  const { leftArrowFallback, locale, ...bindings } = props;

  return {
    ...bindings,
    ...attrs,
    leftArrow: false,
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
    @click-left="onClickLeft"
    @click-right="onClickRight"
  >
    <template v-if="locale || $slots.left || leftArrow" #left>
      <Locale v-if="locale" />
      <slot v-else-if="$slots.left" name="left"></slot>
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
    <template v-if="$slots.title" #title>
      <slot name="title"></slot>
    </template>
    <template v-if="$slots.right" #right>
      <slot name="right"></slot>
    </template>
  </van-nav-bar>
</template>

<style scoped lang="scss">
:deep(.van-nav-bar--fixed) {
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
</style>
