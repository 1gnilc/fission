import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { TabbarItem, Tabbar as VanTabbar } from 'vant';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Tabbar from '#/components/tabbar/index.vue';

import { RouteStub } from './support/route-stub';
import { setupTestI18n } from './support/setup-i18n';

enableAutoUnmount(afterEach);
beforeEach(() => vi.useFakeTimers());
afterEach(() => {
  vi.runOnlyPendingTimers();
  vi.useRealTimers();
});

describe('mobile tabbar', () => {
  it('uses the confirmed five destinations', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: RouteStub, name: 'home', path: '/' },
        {
          component: RouteStub,
          name: 'market',
          path: '/market',
        },
        { component: RouteStub, name: 'team', path: '/team' },
        { component: RouteStub, name: 'fund', path: '/fund' },
        { component: RouteStub, name: 'my', path: '/my' },
      ],
    });
    await router.push('/market');
    await router.isReady();
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupTestI18n();
    const wrapper = mount(Tabbar, {
      global: { plugins: [pinia, router, i18n] },
    });

    expect(
      wrapper.findAllComponents(TabbarItem).map((item) => item.props('name')),
    ).toEqual(['home', 'market', 'team', 'fund', 'my']);
    expect(wrapper.text()).toContain('Market');
  });

  it('keeps My selected on nested personal pages', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          component: RouteStub,
          meta: { tabbarActive: 'my' },
          name: 'my-setting',
          path: '/my/setting',
        },
      ],
    });
    await router.push('/my/setting');
    await router.isReady();
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupTestI18n();
    const wrapper = mount(Tabbar, {
      global: { plugins: [pinia, router, i18n] },
    });

    expect(wrapper.findComponent(VanTabbar).props('modelValue')).toBe('my');
  });
});
