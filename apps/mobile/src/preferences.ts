import type { AppLocale } from '#/locales/locale';

import { DEFAULT_LOCALE, SUPPORTED_LOCALES } from '#/locales/locale';

/** 客户应用持久化偏好。 */
interface Preferences {
  /** 客户当前选择的界面语言。 */
  locale: AppLocale;
}

const defaultPreferences: Preferences = {
  locale: DEFAULT_LOCALE,
};

export { DEFAULT_LOCALE, defaultPreferences, SUPPORTED_LOCALES };
export type { AppLocale, Preferences };
