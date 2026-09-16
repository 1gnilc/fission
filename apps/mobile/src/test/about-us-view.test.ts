import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import AboutUsView from '#/views/my/about-us/index.vue';

const api = vi.hoisted(() => ({
  getCurrentAboutUsContent: vi.fn(),
}));

vi.mock('#/api/core', () => api);

enableAutoUnmount(afterEach);

afterEach(() => {
  vi.runOnlyPendingTimers();
  vi.useRealTimers();
});

describe('about us view', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
    api.getCurrentAboutUsContent.mockResolvedValue(null);
  });

  it('keeps the localized title and shows an empty state before configuration', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: AboutUsView, path: '/my/about-us' }],
    });
    await router.push('/my/about-us');
    await router.isReady();
    const i18n = await setupI18n(createApp(AboutUsView));
    const wrapper = mount(AboutUsView, {
      global: { plugins: [pinia, router, i18n] },
    });
    await flushPromises();

    expect(api.getCurrentAboutUsContent).toHaveBeenCalledOnce();
    expect(wrapper.get('.van-nav-bar__title').text()).toBe('Company profile');
    expect(wrapper.get('.nav-bar__back').attributes('aria-label')).toBe('Back');
    expect(wrapper.get('.about-us-page__state').text()).toContain(
      'Company profile content has not been configured yet.',
    );
    expect(wrapper.find('.about-us-page__rich-text').exists()).toBe(false);
  });

  it('renders the Server-validated rich-text body after configuration', async () => {
    api.getCurrentAboutUsContent.mockResolvedValue({
      body: '<h2>Our mission</h2><p><strong>Dynamic profile</strong></p><img data-object-key="images/profile.png" src="https://images.example.test/images/profile.png">',
    });
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: AboutUsView, path: '/my/about-us' }],
    });
    await router.push('/my/about-us');
    await router.isReady();
    const i18n = await setupI18n(createApp(AboutUsView));
    const wrapper = mount(AboutUsView, {
      global: { plugins: [pinia, router, i18n] },
    });
    await flushPromises();

    const richText = wrapper.get('.about-us-page__rich-text');
    expect(richText.get('h2').text()).toBe('Our mission');
    expect(richText.get('strong').text()).toBe('Dynamic profile');
    expect(richText.get('img').attributes('src')).toBe(
      'https://images.example.test/images/profile.png',
    );
    expect(wrapper.find('.about-us-page__state').exists()).toBe(false);
  });

  it('distinguishes a failed read from unconfigured Content and retries it', async () => {
    api.getCurrentAboutUsContent
      .mockRejectedValueOnce(new Error('content unavailable'))
      .mockResolvedValueOnce({ body: '<p>Recovered profile</p>' });
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: AboutUsView, path: '/my/about-us' }],
    });
    await router.push('/my/about-us');
    await router.isReady();
    const i18n = await setupI18n(createApp(AboutUsView));
    const wrapper = mount(AboutUsView, {
      global: { plugins: [pinia, router, i18n] },
    });
    await flushPromises();

    expect(wrapper.get('.about-us-page__state').text()).toContain(
      'Unable to load company profile.',
    );
    expect(wrapper.get('.about-us-page__state').text()).not.toContain(
      'has not been configured',
    );

    await wrapper.get('.about-us-page__state button').trigger('click');
    await flushPromises();

    expect(api.getCurrentAboutUsContent).toHaveBeenCalledTimes(2);
    expect(wrapper.get('.about-us-page__rich-text').text()).toBe(
      'Recovered profile',
    );
  });
});
