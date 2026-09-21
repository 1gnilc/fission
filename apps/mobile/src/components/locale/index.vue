<script setup lang="ts">
import type { ActionSheetAction } from 'vant';

import type { AppLocale } from '#/locales/locale';

import { computed, ref } from 'vue';
import { useI18n } from 'vue-i18n';

import { loadLocaleMessages } from '#/locales';
import { getLocaleItem, LOCALE_ITEMS } from '#/locales/locale';
import { usePreferences } from '#/stores';

type LocaleAction = ActionSheetAction & { value: AppLocale };

defineOptions({ name: 'Locale' });

const { t } = useI18n();
const preferences = usePreferences();
const show = ref(false);
const current = computed(() => getLocaleItem(preferences.locale));
const actions = computed<LocaleAction[]>(() =>
  LOCALE_ITEMS.filter((item) => item.locale !== 'zh-CN').map((item) => ({
    color:
      item.locale === preferences.locale ? 'var(--color-primary)' : undefined,
    name: item.name,
    subname:
      item.locale === preferences.locale ? t('language.current') : undefined,
    value: item.locale,
  })),
);

async function select(action: LocaleAction) {
  preferences.setLocale(action.value);
  await loadLocaleMessages(action.value);
  show.value = false;
}
</script>

<template>
  <button
    class="locale-trigger"
    type="button"
    :aria-label="current?.name"
    @click="show = true"
  >
    <svg
      width="20"
      height="20"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="1.6"
      aria-hidden="true"
    >
      <circle cx="12" cy="12" r="9" />
      <ellipse cx="12" cy="12" rx="4" ry="9" />
      <path d="M3 12h18" />
    </svg>
  </button>
  <van-action-sheet
    v-model:show="show"
    :actions="actions"
    :cancel-text="t('auth.cancel')"
    :title="t('language.label')"
    teleport="body"
    @select="select"
  />
</template>

<style scoped lang="scss">
.locale-trigger {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  padding: 5px;
  color: var(--van-text-color);
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: var(--radius-round);

  &:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }
}
</style>
