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
  it('keeps the reference page item counts', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.my-page__summary-item')).toHaveLength(3);
    expect(wrapper.findAll('.my-page__quick-action')).toHaveLength(4);
    expect(wrapper.findAll('.my-page__menu-item')).toHaveLength(5);
    expect(wrapper.findAll('.my-page__tier')).toHaveLength(3);
    expect(wrapper.findAll('.my-page__logout')).toHaveLength(1);
  });

  it('renders the static account UI with locally stored images', async () => {
    const wrapper = await mountView();
    const profile = wrapper.find('.my-page__profile');

    expect(wrapper.text()).toContain('-');
    expect(wrapper.text()).toContain('账户余额');
    expect(wrapper.text()).toContain('充值');
    expect(wrapper.text()).toContain('公司简介');
    expect(wrapper.text()).toContain('钻石');
    expect(wrapper.find('.my-page__support-icon').attributes('src')).toContain(
      '/assets/images/my/support.png',
    );
    expect(profile.attributes('style')).toContain('profile-backdrop.png');
    expect(profile.find('.my-page__profile-backdrop').exists()).toBe(false);
  });

  it('opens personal settings from the avatar', async () => {
    const wrapper = await mountView();

    expect(wrapper.get('.my-page__avatar').attributes('href')).toBe(
      '/my/setting',
    );
  });

  it('opens Customer service from the support icon', async () => {
    const wrapper = await mountView();

    expect(wrapper.get('.my-page__support').attributes('href')).toBe(
      '/service',
    );
  });

  it('opens bank accounts from My Bank Cards', async () => {
    const wrapper = await mountView();
    const bankEntry = wrapper
      .findAll('.my-page__quick-action')
      .find((item) => item.text().includes('银行卡'));

    expect(bankEntry?.attributes('href')).toBe('/my/bank-account');
  });

  it('opens withdrawal from My Withdraw', async () => {
    const wrapper = await mountView();
    const withdrawEntry = wrapper
      .findAll('.my-page__quick-action')
      .find((item) => item.text().includes('提现'));

    expect(withdrawEntry?.attributes('href')).toBe('/fund/withdraw');
  });

  it('opens deposit from My Deposit', async () => {
    const wrapper = await mountView();
    const depositEntry = wrapper
      .findAll('.my-page__quick-action')
      .find((item) => item.text().includes('充值'));

    expect(depositEntry?.attributes('href')).toBe('/fund/deposit');
  });

  it('opens the ledger from My Balance details', async () => {
    const wrapper = await mountView();
    const ledgerEntry = wrapper
      .findAll('.my-page__quick-action')
      .find((item) => item.text().includes('余额明细'));

    expect(ledgerEntry?.attributes('href')).toBe('/fund/ledger');
  });

  it('opens linked pages from the service menu', async () => {
    const wrapper = await mountView();
    const menuItems = wrapper.findAll('.my-page__menu-item');
    const inviteEntry = menuItems.find((item) =>
      item.text().includes('邀请好友'),
    );
    const securityEntry = menuItems.find((item) =>
      item.text().includes('安全'),
    );
    const companyEntry = menuItems.find((item) =>
      item.text().includes('公司简介'),
    );

    expect(inviteEntry?.attributes('href')).toBe('/invite');
    expect(securityEntry?.attributes('href')).toBe('/my/security');
    expect(companyEntry?.attributes('href')).toBe('/my/about-us');
  });

  it('opens each referral tier description', async () => {
    const wrapper = await mountView();
    const tiers = wrapper.findAll('.my-page__tier');

    expect(tiers.map((tier) => tier.attributes('href'))).toEqual([
      '/team/referral-tier/desc?tier=gold',
      '/team/referral-tier/desc?tier=platinum',
      '/team/referral-tier/desc?tier=diamond',
    ]);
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
