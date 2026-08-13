import { mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { PullRefresh, List as VanList } from 'vant';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import LedgerView from '#/views/fund/ledger/index.vue';

describe('ledger view', () => {
  it('loads balance records in pages and refreshes only that tab', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.ledger-records__tab')).toHaveLength(3);
    expect(wrapper.get('.ledger-records').classes()).not.toContain(
      'ledger-records--embedded',
    );
    expect(wrapper.findComponent(VanList).props('loading')).toBe(true);
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(3);
    });
    expect(wrapper.findComponent(VanList).props('finished')).toBe(false);

    wrapper.findComponent(VanList).vm.$emit('load');
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(6);
    });

    wrapper.findComponent(VanList).vm.$emit('load');
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(8);
    });
    expect(wrapper.findComponent(VanList).props('finished')).toBe(true);
    expect(wrapper.text()).toContain('注册赠送');
    expect(wrapper.text()).toContain('+₦1,000.00');

    wrapper.findComponent(PullRefresh).vm.$emit('refresh');
    await nextTick();
    expect(wrapper.findComponent(PullRefresh).props('modelValue')).toBe(true);
    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(3);
    });
    expect(wrapper.findComponent(PullRefresh).props('modelValue')).toBe(false);
  });

  it('keeps deposit empty and handles withdrawal error retry independently', async () => {
    const wrapper = await mountView();

    await vi.waitFor(() => {
      expect(wrapper.findAll('.ledger-records__record')).toHaveLength(3);
    });

    await wrapper.findAll('.ledger-records__tab')[1]?.trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('暂无充值记录');
    });
    expect(wrapper.findAll('.ledger-records__record')).toHaveLength(0);
    expect(wrapper.findComponent(VanList).props('finished')).toBe(true);

    await wrapper.findAll('.ledger-records__tab')[2]?.trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.find('.van-list__error-text').exists()).toBe(true);
    });
    expect(wrapper.text()).toContain('加载失败，点击重试');
    expect(wrapper.text()).not.toContain('暂无提现记录');

    await wrapper.get('.van-list__error-text').trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('暂无提现记录');
    });
    expect(wrapper.findAll('.ledger-records__record')).toHaveLength(0);

    await wrapper.findAll('.ledger-records__tab')[0]?.trigger('click');
    expect(
      wrapper.findAll('.ledger-records__record').length,
    ).toBeGreaterThanOrEqual(3);
    expect(wrapper.text()).toContain('注册赠送');
  });

  async function mountView() {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: LedgerView, path: '/fund/ledger' }],
    });
    await router.push('/fund/ledger');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(LedgerView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });
  }
});
