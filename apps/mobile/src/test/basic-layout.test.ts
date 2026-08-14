import { flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter, RouterView } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { AuthLayout } from '#/components/auth';
import { BasicLayout } from '#/layouts';
import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';

import { createRouteStub } from './support/route-stub';

describe('basic layout', () => {
  it('renders the matched page through the authentication boundary', async () => {
    const layoutModule = await BasicLayout();
    const layout = layoutModule.default;
    const page = createRouteStub({
      name: 'LayoutExamplePage',
      text: 'Layout example',
    });
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          children: [{ component: page, path: '' }],
          component: BasicLayout,
          path: '/',
        },
      ],
    });
    await router.push('/');
    await router.isReady();

    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(RouterView, {
      global: { plugins: [pinia, router, i18n] },
    });
    await flushPromises();

    expect(wrapper.findComponent(layout).exists()).toBe(true);
    expect(wrapper.findComponent(page).exists()).toBe(true);
    expect(wrapper.findComponent(AuthLayout).exists()).toBe(true);
  });
});
