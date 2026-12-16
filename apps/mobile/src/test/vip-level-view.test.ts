import type { VipLevelProgress } from '#/api/core';

import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { getVipLevelProgress } from '#/api/core';
import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import VipLevelView from '#/views/my/vip-level.vue';

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  getVipLevelProgress: vi.fn(),
}));

enableAutoUnmount(afterEach);

const RULES = [
  '1000',
  '8000',
  '15000',
  '20000',
  '35000',
  '50000',
  '75000',
  '100000',
  '150000',
  '200000',
].map((experienceThreshold, index) => ({
  experienceThreshold,
  vipBonusRate: index === 0 ? '0.00' : '0.10',
  vipLevel: index + 1,
}));

describe('vip level view', () => {
  it('uses the earned level and current thresholds when the level is retained after a threshold increase', async () => {
    const { router, wrapper } = await mountView({
      nextVipLevel: 3,
      remainingExperience: '9000.00',
      rules: RULES,
      vipExperience: '6000.00',
      vipLevel: 2,
    });
    await vi.waitFor(() => {
      expect(wrapper.get('h1').text()).toBe('VIP2');
    });
    expect(
      wrapper.get('[role="progressbar"]').attributes('aria-valuenow'),
    ).toBe('40');
    expect(wrapper.text()).toContain('距 VIP3 还差 9,000 经验');
    expect(wrapper.text()).toContain('累计经验 6,000');
    expect(wrapper.get('.vip-level-page__bonus').text()).toContain('0.10%');
    expect(wrapper.get('tbody tr:first-child td:last-child').text()).toBe('—');
    expect(wrapper.get('tr[aria-current="true"] td:last-child').text()).toBe(
      '0.10%',
    );
    expect(wrapper.text()).toContain('可额外获得 ₦50');
    expect(wrapper.findAll('tbody tr')).toHaveLength(10);
    expect(wrapper.get('tr[aria-current="true"]').text()).toContain('8,000');
    const nextRow = wrapper.get('tbody tr:nth-child(3)');
    expect(nextRow.get('th').text()).toContain('下一等级');
    expect(nextRow.get('td').text()).toBe('15,000');

    await wrapper.get('button.van-button').trigger('click');
    await vi.waitFor(() =>
      expect(router.currentRoute.value.name).toBe('market'),
    );
  });

  it('starts configured standard members at zero progress toward VIP1', async () => {
    const { wrapper } = await mountView({
      nextVipLevel: 1,
      remainingExperience: '1000.00',
      rules: RULES,
      vipExperience: '0.00',
      vipLevel: 0,
    });
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('普通会员'));
    expect(
      wrapper.get('[role="progressbar"]').attributes('aria-valuenow'),
    ).toBe('0');
    expect(wrapper.text()).toContain('距 VIP1 还差 1,000 经验');
    expect(wrapper.find('.vip-level-page__bonus').exists()).toBe(false);
    expect(wrapper.findAll('thead th')).toHaveLength(3);
  });

  it('hides the bonus column, current bonus and example when all rates are zero', async () => {
    const { wrapper } = await mountView({
      rules: RULES.map((rule) => ({ ...rule, vipBonusRate: '0.00' })),
      vipExperience: '215000.00',
      vipLevel: 10,
    });
    await vi.waitFor(() => expect(wrapper.findAll('thead th')).toHaveLength(2));
    expect(wrapper.text()).not.toContain('加成');
    expect(wrapper.findAll('tbody tr')).toHaveLength(10);
  });

  it('keeps precise accumulated XP visible before thresholds are configured', async () => {
    const { wrapper } = await mountView({
      rules: [],
      vipExperience: '123456789012345678901.50',
      vipLevel: 0,
    });
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('普通会员'));
    expect(wrapper.text()).toContain('累计经验 123,456,789,012,345,678,901.5');
    expect(wrapper.text()).toContain('已为您保留累计经验');
    expect(wrapper.find('table').exists()).toBe(false);
    expect(wrapper.find('[role="progressbar"]').exists()).toBe(false);
  });

  it('shows continued XP earning and all thresholds at VIP10', async () => {
    const { wrapper } = await mountView({
      rules: RULES,
      vipExperience: '215000.09',
      vipLevel: 10,
    });
    await vi.waitFor(() => expect(wrapper.get('h1').text()).toBe('VIP10'));
    expect(wrapper.findAll('tbody tr')).toHaveLength(10);
    expect(wrapper.text()).toContain('累计经验 215,000.09');
    expect(wrapper.text()).toContain('购买产品仍可获得经验');
    expect(wrapper.find('[role="progressbar"]').exists()).toBe(false);
  });

  async function mountView(progress: VipLevelProgress) {
    vi.mocked(getVipLevelProgress).mockResolvedValueOnce(progress);
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    useAuthStore().setAccessToken('access');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: VipLevelView, name: 'vip-level', path: '/vip-level' },
        {
          component: { template: '<main />' },
          name: 'market',
          path: '/market',
        },
      ],
    });
    await router.push('/vip-level');
    const i18n = await setupI18n(createApp(VipLevelView));
    const wrapper = mount(VipLevelView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    return { router, wrapper };
  }
});
