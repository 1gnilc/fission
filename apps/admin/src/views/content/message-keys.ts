import type { ContentApi } from '#/api/content';

const contentLocaleMessageKeys = {
  'en-US': 'page.contentCommon.locales.en-US',
  'ha-NG': 'page.contentCommon.locales.ha-NG',
  'yo-NG': 'page.contentCommon.locales.yo-NG',
} as const satisfies Record<ContentApi.Locale, string>;

const announcementScopeMessageKeys = {
  ALL_CUSTOMERS: 'page.announcement.scopes.ALL_CUSTOMERS',
  SPECIFIC_CUSTOMERS: 'page.announcement.scopes.SPECIFIC_CUSTOMERS',
} as const satisfies Record<ContentApi.AnnouncementScope, string>;

export { announcementScopeMessageKeys, contentLocaleMessageKeys };
