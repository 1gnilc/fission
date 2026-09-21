import type { SupportedLocale } from '@vben-core/shared/constants';

import {
  FALLBACK_LOCALE,
  SUPPORTED_LOCALES,
} from '@vben-core/shared/constants';

type AppLocale = SupportedLocale;

const DEFAULT_LOCALE: AppLocale = FALLBACK_LOCALE;

interface LocaleItem {
  locale: AppLocale;
  name: string;
}

const LOCALE_ITEMS: LocaleItem[] = [
  { locale: 'en-US', name: 'English' },
  { locale: 'zh-CN', name: '简体中文' },
  { locale: 'ha-NG', name: 'Hausa' },
  { locale: 'yo-NG', name: 'Yorùbá' },
];

function getLocaleItem(locale: null | string | undefined) {
  return LOCALE_ITEMS.find((item) => item.locale === locale) ?? null;
}

export { DEFAULT_LOCALE, getLocaleItem, LOCALE_ITEMS, SUPPORTED_LOCALES };
export type { AppLocale, LocaleItem };
