import { createApp, nextTick } from 'vue';

import { describe, expect, it } from 'vitest';

import { BasicLayout } from '#/layouts';
import { loadLocaleMessages, setupI18n } from '#/locales';
import { router, setupRouter } from '#/router';
import { routes } from '#/router/routes';
import { initStores, usePreferences } from '#/stores';

describe('router setup', () => {
  it('loads application pages through the basic layout', () => {
    const [rootRoute] = routes;

    expect(rootRoute?.component).toBe(BasicLayout);
    expect(rootRoute?.children?.map(({ path }) => path)).toEqual([
      '',
      'market',
      'market/product-orders',
      'market/product-ledger',
      'team',
      'fund',
      'fund/deposit',
      'fund/deposit/records',
      'fund/withdraw',
      'fund/withdraw/records',
      'fund/ledger',
      'my',
      'my/setting',
      'my/security',
      'my/security/login-password',
      'my/security/payment-password',
      'my/about-us',
      'team/referral-tier/desc',
      'my/bank-account',
      'my/bank-account/bind',
      'my/bank-account/options',
      'login',
      'register',
      'my/privacy-policy',
      'invite',
      'service',
      'news/:id',
      'news/list',
      ':pathMatch(.*)*',
    ]);
    expect(rootRoute?.children?.map(({ name }) => name)).toEqual([
      'home',
      'market',
      'market-product-orders',
      'market-product-ledger',
      'team',
      'fund',
      'deposit',
      'deposit-records',
      'withdraw',
      'withdraw-records',
      'ledger',
      'my',
      'my-setting',
      'my-security',
      'my-security-login-password',
      'my-security-payment-password',
      'about-us',
      'referral-tier-desc',
      'bank-account',
      'bank-account-bind',
      'bank-account-options',
      'login',
      'register',
      'privacy-policy',
      'invite',
      'service',
      'news',
      'news-list',
      'not-found',
    ]);
    const children = rootRoute?.children ?? [];
    expect(
      children.find(({ name }) => name === 'market')?.meta?.requiresAuth,
    ).toBeUndefined();
    expect(
      children.find(({ name }) => name === 'market-product-orders')?.meta
        ?.tabbarActive,
    ).toBe('market');
    expect(
      children.find(({ name }) => name === 'market-product-ledger')?.meta
        ?.tabbarActive,
    ).toBe('market');
    expect(
      children.find(({ name }) => name === 'market-product-orders')?.meta
        ?.requiresAuth,
    ).toBe(true);
    expect(
      children.find(({ name }) => name === 'market-product-ledger')?.meta
        ?.requiresAuth,
    ).toBe(true);
    expect(
      children.find(({ name }) => name === 'invite')?.meta?.requiresAuth,
    ).toBe(true);
    expect(
      children.find(({ name }) => name === 'about-us')?.meta?.requiresAuth,
    ).toBeUndefined();
    for (const name of [
      'team',
      'fund',
      'deposit',
      'deposit-records',
      'withdraw',
      'withdraw-records',
      'ledger',
      'my',
      'my-setting',
      'my-security',
      'bank-account',
      'bank-account-bind',
      'bank-account-options',
    ]) {
      expect(
        children.find((route) => route.name === name)?.meta?.requiresAuth,
      ).toBe(true);
    }
    expect(
      children.find(({ name }) => name === 'my-setting')?.meta?.tabbarActive,
    ).toBeUndefined();
    expect(
      children.find(({ name }) => name === 'my-security')?.meta?.tabbarActive,
    ).toBeUndefined();
    expect(
      children.find(({ name }) => name === 'about-us')?.meta?.tabbarActive,
    ).toBeUndefined();
    expect(
      children.find(({ name }) => name === 'referral-tier-desc')?.meta
        ?.tabbarActive,
    ).toBeUndefined();
    expect(
      children.find(({ name }) => name === 'login')?.meta?.tabbar,
    ).toBeUndefined();
    expect(
      children.find(({ name }) => name === 'register')?.meta?.tabbar,
    ).toBeUndefined();
  });

  it('synchronizes the localized page title', async () => {
    const app = createApp({});
    await initStores(app, { namespace: 'mobile-router-setup-test' });
    const preferencesStore = usePreferences();
    preferencesStore.setLocale('zh-CN');
    await setupI18n(app);
    await router.push('/');
    await setupRouter(app);
    await nextTick();

    expect(document.title).toBe(
      'Quality Integration - Quality Integration Mobile',
    );

    await router.push('/my');
    await nextTick();
    expect(document.title).toBe('我的 - Quality Integration Mobile');

    preferencesStore.setLocale('en-US');
    await loadLocaleMessages('en-US');
    await nextTick();
    expect(document.title).toBe('My - Quality Integration Mobile');
  });
});
