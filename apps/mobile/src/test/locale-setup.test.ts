import { createApp, defineComponent } from 'vue';

import dayjs from 'dayjs';
import { useCurrentLang } from 'vant';
import { describe, expect, it } from 'vitest';

import { $t, $te, coreSetup, loadLocaleMessages, setupI18n } from '#/locales';
import { initStores, usePreferences } from '#/stores';

const TestRoot = defineComponent({ name: 'TestRoot', render: () => null });
const localeResources = import.meta.glob('../locales/langs/*/*.json', {
  eager: true,
});
const viewSources = import.meta.glob('../views/**/*.vue', {
  eager: true,
  import: 'default',
  query: '?raw',
}) as Record<string, string>;
const supportedLocales = ['en-US', 'zh-CN', 'ha-NG', 'yo-NG'] as const;

function flattenMessages(
  value: unknown,
  prefix = '',
  messages: Record<string, unknown> = {},
) {
  if (Array.isArray(value)) {
    value.forEach((item, index) => {
      flattenMessages(item, `${prefix}.${index}`, messages);
    });
    return messages;
  }

  if (value && typeof value === 'object') {
    Object.entries(value).forEach(([key, item]) => {
      flattenMessages(item, prefix ? `${prefix}.${key}` : key, messages);
    });
    return messages;
  }

  messages[prefix] = value;
  return messages;
}

function getPlaceholders(value: unknown) {
  const placeholders = [...String(value).matchAll(/\{([^}]+)\}/g)].map(
    (match) => match[1],
  );
  return [...new Set(placeholders)].toSorted();
}

describe('locale setup', () => {
  it('uses explicit keys for finite translated values', () => {
    const dynamicTranslationCalls = Object.entries(viewSources).flatMap(
      ([path, source]) =>
        [...source.matchAll(/\bt\(\s*`|`[a-z][\w-]*(?:\.[\w-]+)+\.\$\{/gi)].map(
          (match) =>
            `${path}:${source.slice(0, match.index).split('\n').length}`,
        ),
    );

    expect(dynamicTranslationCalls).toEqual([]);
  });

  it('stores each message namespace in its own locale resource', () => {
    expect(Object.keys(localeResources)).toEqual(
      expect.arrayContaining([
        '../locales/langs/en-US/home.json',
        '../locales/langs/ha-NG/home.json',
        '../locales/langs/yo-NG/home.json',
        '../locales/langs/zh-CN/home.json',
      ]),
    );
    expect(Object.keys(localeResources)).not.toContain(
      '../locales/langs/en-US/common.json',
    );
    expect(Object.keys(localeResources)).not.toContain(
      '../locales/langs/zh-CN/common.json',
    );
  });

  it('keeps locale keys and interpolation placeholders aligned', () => {
    const messagesByLocale = Object.fromEntries(
      supportedLocales.map((locale) => {
        const messages = Object.fromEntries(
          Object.entries(localeResources)
            .filter(([resourcePath]) =>
              resourcePath.startsWith(`../locales/langs/${locale}/`),
            )
            .map(([resourcePath, module]) => [
              resourcePath.slice(
                `../locales/langs/${locale}/`.length,
                -'.json'.length,
              ),
              (module as { default: unknown }).default,
            ]),
        );
        return [locale, flattenMessages(messages)];
      }),
    ) as Record<(typeof supportedLocales)[number], Record<string, unknown>>;
    const englishMessages = messagesByLocale['en-US'];
    const englishKeys = Object.keys(englishMessages).toSorted();

    for (const locale of supportedLocales.slice(1)) {
      const localeMessages = messagesByLocale[locale];

      expect(Object.keys(localeMessages).toSorted()).toEqual(englishKeys);
      for (const key of englishKeys) {
        expect(getPlaceholders(localeMessages[key])).toEqual(
          getPlaceholders(englishMessages[key]),
        );
      }
    }
  });

  it('loads and activates messages through coreSetup', async () => {
    await coreSetup(createApp(TestRoot), {
      defaultLocale: 'en-US',
      loadMessages: async (locale) => ({ probe: `message-${locale}` }),
    });

    expect(document.documentElement.lang).toBe('en-US');
    expect($t('probe')).toBe('message-en-US');
  });

  it('synchronizes HTML, Vant, and Day.js locales', async () => {
    const app = createApp(TestRoot);
    await initStores(app, { namespace: 'mobile-locale-setup-test' });
    const preferences = usePreferences();
    preferences.setLocale('zh-CN');
    await setupI18n(app);

    expect(document.documentElement.lang).toBe('zh-CN');
    expect(useCurrentLang().value).toBe('zh-CN');
    expect(dayjs.locale()).toBe('zh-cn');
    expect(preferences.locale).toBe('zh-CN');
    expect($te('home.title')).toBe(true);
    expect($t('home.title')).toBe('Quality Integration');
    expect($te('my.title')).toBe(true);
    expect($t('my.title')).toBe('我的');

    preferences.setLocale('en-US');
    await loadLocaleMessages('en-US');

    expect(document.documentElement.lang).toBe('en-US');
    expect(useCurrentLang().value).toBe('en-US');
    expect(dayjs.locale()).toBe('en');
    expect(preferences.locale).toBe('en-US');
    expect($t('my.title')).toBe('Account');

    preferences.setLocale('ha-NG');
    await loadLocaleMessages('ha-NG');
    expect(useCurrentLang().value).toBe('ha-NG');
    expect(dayjs.locale()).toBe('en');
    expect($t('my.title')).toBe('Asusu');

    preferences.setLocale('yo-NG');
    await loadLocaleMessages('yo-NG');
    expect(useCurrentLang().value).toBe('yo-NG');
    expect(dayjs.locale()).toBe('yo');
    expect($t('my.title')).toBe('Akọọlẹ');
  });
});
