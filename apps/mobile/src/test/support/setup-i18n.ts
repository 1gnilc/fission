import { createApp } from 'vue';

import { setupI18n } from '#/locales';

export function setupTestI18n() {
  return setupI18n(createApp({}));
}
