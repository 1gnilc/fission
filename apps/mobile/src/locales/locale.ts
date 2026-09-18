import type { SupportedLocale } from '@vben-core/shared/constants';

import {
  FALLBACK_LOCALE,
  SUPPORTED_LOCALES,
} from '@vben-core/shared/constants';

import enUSFlag from '#/assets/flags/en-US.png';
import haNGFlag from '#/assets/flags/ha-NG.png';
import yoNGFlag from '#/assets/flags/yo-NG.png';
import zhCNFlag from '#/assets/flags/zh-CN.png';

/** 客户应用支持的界面语言标识。 */
type AppLocale = SupportedLocale;

const DEFAULT_LOCALE: AppLocale = FALLBACK_LOCALE;

/** 语言选择器中的语言与展示资料。 */
interface LocaleItem {
  /** 语言对应的旗帜图标标识。 */
  flags: string;
  /** 可选择的应用语言。 */
  locale: AppLocale;
  /** 语言的显示名称。 */
  name: string;
}

const LOCALE_ITEMS: LocaleItem[] = [
  { flags: enUSFlag, locale: 'en-US', name: 'English' },
  { flags: zhCNFlag, locale: 'zh-CN', name: '简体中文' },
  { flags: haNGFlag, locale: 'ha-NG', name: 'Hausa' },
  { flags: yoNGFlag, locale: 'yo-NG', name: 'Yorùbá' },
];

function getLocaleItem(locale: null | string | undefined) {
  return LOCALE_ITEMS.find((item) => item.locale === locale) ?? null;
}

export { DEFAULT_LOCALE, getLocaleItem, LOCALE_ITEMS, SUPPORTED_LOCALES };
export type { AppLocale, LocaleItem };
