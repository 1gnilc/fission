import { beforeEach, describe, expect, it, vi } from 'vitest';

import enPage from './langs/en-US/page.json';
import haPage from './langs/ha-NG/page.json';
import yoPage from './langs/yo-NG/page.json';
import zhPage from './langs/zh-CN/page.json';

const localeRuntime = vi.hoisted(() => ({
  loadLocaleMessages: vi.fn(),
  locale: { value: 'zh-CN' },
  setLocaleMessage: vi.fn(),
}));
const dayjsRuntime = vi.hoisted(() => ({ locale: vi.fn() }));

vi.mock('@vben/locales', () => ({
  $t: (key: string) => key,
  i18n: {
    global: {
      fallbackLocale: { value: 'zh-CN' },
      locale: localeRuntime.locale,
      setLocaleMessage: localeRuntime.setLocaleMessage,
    },
  },
  loadCoreLocaleMessages: vi.fn(async () => ({ common: { ok: 'OK' } })),
  loadLocaleMessages: localeRuntime.loadLocaleMessages,
  loadLocalesMapFromDir: vi.fn(() => ({
    'en-US': async () => ({ default: {} }),
    'ha-NG': async () => ({ default: {} }),
    'yo-NG': async () => ({ default: {} }),
    'zh-CN': async () => ({ default: {} }),
  })),
  setupI18n: vi.fn(),
}));
vi.mock('@vben/preferences', () => ({
  preferences: { app: { locale: 'zh-CN' } },
}));
vi.mock('dayjs', () => ({ default: { locale: dayjsRuntime.locale } }));
vi.mock('element-plus/es/locale/lang/en', () => ({ default: {} }));
vi.mock('element-plus/es/locale/lang/zh-cn', () => ({ default: {} }));

describe('admin locale runtime', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localeRuntime.locale.value = 'zh-CN';
  });

  it('replaces every locale without temporarily switching the active locale', async () => {
    const { applyDynamicMessages } = await import('./index');

    await applyDynamicMessages({
      'en-US': { menu: { title: 'Menu' } },
      'zh-CN': { menu: { title: '菜单' } },
    });

    expect(localeRuntime.setLocaleMessage).toHaveBeenCalledTimes(4);
    expect(localeRuntime.setLocaleMessage).toHaveBeenCalledWith(
      'en-US',
      expect.objectContaining({ menu: { title: 'Menu' } }),
    );
    expect(localeRuntime.setLocaleMessage).toHaveBeenCalledWith(
      'zh-CN',
      expect.objectContaining({ menu: { title: '菜单' } }),
    );
    expect(localeRuntime.setLocaleMessage).toHaveBeenCalledWith(
      'ha-NG',
      expect.any(Object),
    );
    expect(localeRuntime.setLocaleMessage).toHaveBeenCalledWith(
      'yo-NG',
      expect.any(Object),
    );
    expect(localeRuntime.locale.value).toBe('zh-CN');
    expect(localeRuntime.loadLocaleMessages).not.toHaveBeenCalled();
    expect(dayjsRuntime.locale).not.toHaveBeenCalled();
  });

  it('provides every Customer workflow key in Hausa and Yoruba', () => {
    expect(messageKeys(haPage.customer)).toEqual(messageKeys(enPage.customer));
    expect(messageKeys(yoPage.customer)).toEqual(messageKeys(enPage.customer));
  });

  it('provides every editorial-content workflow key in all supported locales', () => {
    for (const page of [haPage, yoPage, zhPage]) {
      expect(messageKeys(page.contentCommon)).toEqual(
        messageKeys(enPage.contentCommon),
      );
      expect(messageKeys(page.aboutUs)).toEqual(messageKeys(enPage.aboutUs));
      expect(messageKeys(page.announcement)).toEqual(
        messageKeys(enPage.announcement),
      );
    }
  });

  it('provides localized Referral Tier names in every supported locale', () => {
    expect(enPage.referralTiers).toEqual({
      DIAMOND: 'Diamond',
      GOLD: 'Gold',
      PLATINUM: 'Platinum',
      REGULAR: 'Regular',
    });
    expect(haPage.referralTiers).toEqual({
      DIAMOND: "Lu'u-lu'u",
      GOLD: 'Zinariya',
      PLATINUM: 'Platinum',
      REGULAR: 'Na yau da kullum',
    });
    expect(yoPage.referralTiers).toEqual({
      DIAMOND: 'Dáyámọ́ńdì',
      GOLD: 'Wúrà',
      PLATINUM: 'Platinum',
      REGULAR: 'Déédéé',
    });
    expect(zhPage.referralTiers).toEqual({
      DIAMOND: '钻石',
      GOLD: '黄金',
      PLATINUM: '铂金',
      REGULAR: '普通',
    });
  });

  it('provides product ledger type names in every supported locale', () => {
    expect(enPage.finance.ledgerTypes).toMatchObject({
      PRODUCT_EARNING_TRANSFER: 'Product earnings transfer',
      PRODUCT_PURCHASE: 'Product purchase',
    });
    expect(haPage.finance.ledgerTypes).toMatchObject({
      PRODUCT_EARNING_TRANSFER: "Canja kuɗin samun samfur zuwa ma'auni",
      PRODUCT_PURCHASE: 'Siyan samfur',
    });
    expect(yoPage.finance.ledgerTypes).toMatchObject({
      PRODUCT_EARNING_TRANSFER: 'Gbigbe èrè ọ̀jà sí ìwọ̀ntúnwọ̀nsì',
      PRODUCT_PURCHASE: 'Ríra ọ̀jà',
    });
    expect(zhPage.finance.ledgerTypes).toMatchObject({
      PRODUCT_EARNING_TRANSFER: '收益产品收益转入余额',
      PRODUCT_PURCHASE: '收益产品购买',
    });
  });
});

function messageKeys(value: object, prefix = ''): string[] {
  return Object.entries(value)
    .flatMap(([key, child]) => {
      const path = prefix ? `${prefix}.${key}` : key;
      return typeof child === 'object' && child !== null
        ? messageKeys(child, path)
        : [path];
    })
    .toSorted();
}
