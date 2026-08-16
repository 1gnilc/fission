import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import AboutUsView from '#/views/my/about-us/index.vue';

describe('about us view', () => {
  it('renders the reference content and locally stored images', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: AboutUsView, path: '/my/about-us' }],
    });
    await router.push('/my/about-us');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(AboutUsView, {
      global: { plugins: [pinia, router, i18n] },
    });
    const images = wrapper.findAll('.about-us-page__image');

    expect(wrapper.text()).toContain(
      'Quality Integration is located in Brookfield Square, New York.',
    );
    expect(wrapper.text()).toContain(
      'Quality Integration aims to replace traditional technologies with 5G artificial intelligence',
    );
    expect(wrapper.get('.van-nav-bar__title').text()).toBe('Company profile');
    expect(wrapper.get('.nav-bar__back').attributes('aria-label')).toBe('Back');
    expect(images).toHaveLength(5);
    expect(
      images.map((image) =>
        image.attributes('src')?.replace(/^.*\/assets/, '/assets'),
      ),
    ).toEqual([
      '/assets/images/about-us/nigeria.jpg',
      '/assets/images/about-us/5g-stage.jpg',
      '/assets/images/about-us/quality-integration-ai.png',
      '/assets/images/about-us/5g-network.jpg',
      '/assets/images/about-us/quality-integration-vision.png',
    ]);
  });
});
