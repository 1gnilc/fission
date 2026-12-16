import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { getVipLevelProgress } from '#/api/core';
import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import MyView from '#/views/my/index.vue';

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  getVipLevelProgress: vi.fn(),
}));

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

    expect(wrapper.get('.my-page__avatar').attributes('href')).toBe('/setting');
    expect(wrapper.get('.my-page__settings').attributes('href')).toBe(
      '/setting',
    );
    expect(routes('.my-page__quick-action')).toEqual({
      余额明细: '/fund/ledger',
      充值: '/fund/deposit',
      提现: '/fund/withdraw',
      收款账户: '/bank-account',
    });
    expect(routes('.my-page__menu-item')).toEqual({
      公司简介: '/about-us',
      安全: '/security',
      邀请好友: '/invite',
      幸运抽奖: '/lottery',
    });
    expect(routes('.my-page__tier')).toEqual({
      铂金: '/team/referral-tier/desc?tier=platinum',
      钻石: '/team/referral-tier/desc?tier=diamond',
      黄金: '/team/referral-tier/desc?tier=gold',
    });
  });

  it('loads VIP progress independently of the profile and links to the VIP levels', async () => {
    vi.mocked(getVipLevelProgress).mockResolvedValueOnce({
      rules: [],
      vipExperience: '1500.50',
      vipLevel: 0,
    });

    const wrapper = await mountView(true);
    await vi.waitFor(() => {
      expect(wrapper.get('.my-page__profile').text()).toContain('Amara');
      expect(wrapper.get('.vip-level-entry').text()).toContain('普通会员');
      expect(wrapper.get('.vip-level-entry').text()).toContain(
        '累计经验 1,500.5',
      );
    });
    expect(wrapper.get('.vip-level-entry').attributes('href')).toBe(
      '/vip-level',
    );
    expect(getVipLevelProgress).toHaveBeenCalledOnce();
  });

  async function mountView(authenticated = false) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    if (authenticated) {
      const auth = useAuthStore();
      const customer = {
        dialCode: '234',
        nickname: 'Amara',
        phone: '8012345678',
      };
      auth.setAccessToken('access');
      auth.userInfo = customer;
      vi.spyOn(auth, 'getUserInfo').mockResolvedValue(customer);
    }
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
        {
          component: { template: '<main />' },
          name: 'vip-level',
          path: '/vip-level',
        },
        { component: { template: '<main />' }, path: '/:pathMatch(.*)*' },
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
