import type { ContentApi } from '#/api/content';

const contentLocaleMessageKeys = {
  'en-US': 'contentCommon.locales.en-US',
  'ha-NG': 'contentCommon.locales.ha-NG',
  'yo-NG': 'contentCommon.locales.yo-NG',
} as const satisfies Record<ContentApi.Locale, string>;

const announcementScopeMessageKeys = {
  ALL_CUSTOMERS: 'announcement.scopes.ALL_CUSTOMERS',
  SPECIFIC_CUSTOMERS: 'announcement.scopes.SPECIFIC_CUSTOMERS',
} as const satisfies Record<ContentApi.AnnouncementScope, string>;

export { announcementScopeMessageKeys, contentLocaleMessageKeys };
