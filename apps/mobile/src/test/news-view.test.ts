import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import NewsView from '#/views/home/news/index.vue';
import newsViewSource from '#/views/home/news/index.vue?raw';
import NewsListView from '#/views/home/news/list.vue';
import newsListViewSource from '#/views/home/news/list.vue?raw';

describe('news views', () => {
  it.each([
    ['detail', newsViewSource],
    ['list', newsListViewSource],
  ])('uses shared theme colors in the %s view', (_, source) => {
    expect(source).toContain('var(--color-canvas)');
    expect(source).toContain('var(--color-text)');
    expect(source).not.toMatch(/#[\da-f]{3,8}/i);
  });

  it('renders the fixed article metadata and rich text body', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsView));

    const wrapper = mount(NewsView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true },
      },
    });

    expect(wrapper.get('.news-page__title').text()).toBe(
      'The deep application of 5G technology in traditional industries is a major driver of economic growth.',
    );
    expect(wrapper.findAll('.news-page__meta-item')).toHaveLength(3);
    expect(wrapper.get('.news-page__meta').text()).toContain('By Novum');
    expect(wrapper.get('.news-page__meta').text()).toContain('2026-01-12');
    expect(wrapper.get('.news-page__meta').text()).toContain('12,163 views');
    expect(wrapper.findAll('.news-page__rich-text h2')).toHaveLength(2);
    expect(wrapper.get('.news-page__rich-text').text()).toContain(
      '5G has driven traffic growth and spawned new business models.',
    );
  });

  it('renders localized article copy after changing locale', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const i18n = await setupI18n(createApp(NewsView));

    const wrapper = mount(NewsView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true },
      },
    });

    expect(wrapper.get('.news-page__title').text()).toBe(
      '5G 技术在传统行业的深入应用，是推动经济增长的重要动力。',
    );
    expect(wrapper.get('.news-page__rich-text').text()).toContain(
      '5G has driven traffic growth and spawned new business models.',
    );
    expect(wrapper.get('.news-page__image').attributes('alt')).toBe(
      '尼日利亚地图',
    );
  });

  it('renders the static article list and opens the detail page', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsListView));
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: NewsView, name: 'news', path: '/news' },
        {
          component: NewsListView,
          name: 'news-list',
          path: '/news/list',
        },
      ],
    });
    await router.push('/news/list');
    await router.isReady();

    const wrapper = mount(NewsListView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });

    expect(wrapper.findAll('.news-list-page__item')).toHaveLength(4);
    expect(wrapper.text()).toContain('Articles of interest');
    expect(wrapper.text()).toContain('14,023 views');

    await wrapper.get('.news-list-page__item').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('news');
    });
  });
});
