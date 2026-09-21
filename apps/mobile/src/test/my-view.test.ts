import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import MyView from '#/views/my/index.vue';

enableAutoUnmount(afterEach);

describe('my view', () => {
  it('routes Customer actions to their owning workflows', async () => {
    const wrapper = await mountView();
    const routes = (selector: string) =>
      Object.fromEntries(
        wrapper
          .findAll(selector)
          .filter((item) => item.attributes('href'))
          .map((item) => [item.text(), item.attributes('href')]),
      );

    expect(wrapper.get('.my-page__avatar').attributes('href')).toBe(
      '/my/setting',
    );
    expect(wrapper.get('.my-page__settings').attributes('href')).toBe(
      '/my/setting',
    );
    expect(routes('.my-page__quick-action')).toEqual({
      余额明细: '/fund/ledger',
      充值: '/fund/deposit',
      提现: '/fund/withdraw',
      收款账户: '/my/bank-account',
    });
    expect(routes('.my-page__menu-item')).toEqual({
      公司简介: '/my/about-us',
      安全: '/my/security',
      邀请好友: '/invite',
    });
    expect(routes('.my-page__tier')).toEqual({
      铂金: '/team/referral-tier/desc?tier=platinum',
      钻石: '/team/referral-tier/desc?tier=diamond',
      黄金: '/team/referral-tier/desc?tier=gold',
    });
  });

  async function mountView() {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: MyView, path: '/my' },
        {
          component: { template: '<div />' },
          name: 'referral-tier-desc',
          path: '/team/referral-tier/desc',
        },
        { component: { template: '<div />' }, path: '/service' },
      ],
    });
    await router.push('/my');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    return mount(MyView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
  }
});
