import { flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { setCurrentTimezone } from '@vben/utils';

import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import NewsView from '#/views/home/news/index.vue';
import newsViewSource from '#/views/home/news/index.vue?raw';
import NewsListView from '#/views/home/news/list.vue';
import newsListViewSource from '#/views/home/news/list.vue?raw';

const api = vi.hoisted(() => ({
  getEnabledNewsDetail: vi.fn(),
  getEnabledNewsPage: vi.fn(),
}));

vi.mock('#/api/core', () => api);

const summary = {
  coverImageUrl: 'https://images.example.test/images/cover.png',
  id: '7',
  publicationTime: '2026-01-12T10:15:30Z',
  title: 'Dynamic News title',
  viewCount: '14023',
};

function createNewsRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { component: NewsView, name: 'news', path: '/news/:id' },
      { component: NewsListView, name: 'news-list', path: '/news/list' },
    ],
  });
}

describe('news views', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setCurrentTimezone('UTC');
    api.getEnabledNewsDetail.mockResolvedValue({
      ...summary,
      author: 'Quality Integration',
      body: '<p><strong>Backend Body</strong></p>',
    });
    api.getEnabledNewsPage.mockResolvedValue({
      currentPage: 1,
      list: [summary],
      pageSize: 10,
      totalCount: 1,
      totalPage: 1,
    });
  });

  it.each([
    ['detail', newsViewSource],
    ['list', newsListViewSource],
  ])('uses shared theme colors in the %s view', (_, source) => {
    expect(source).toContain('var(--color-canvas)');
    expect(source).toContain('var(--color-text)');
    expect(source).not.toMatch(/#[\da-f]{3,8}/i);
  });

  it('renders detail images at full width with their natural height', () => {
    expect(newsViewSource).toMatch(
      /&__image\s*\{[^}]*width:\s*100%;[^}]*height:\s*auto;/s,
    );
    expect(newsViewSource).toMatch(
      /:deep\(img\)\s*\{[^}]*width:\s*100%;[^}]*height:\s*auto;/s,
    );
    expect(newsViewSource).not.toMatch(/&__media\s*\{[^}]*aspect-ratio:/s);
  });

  it('loads localized News detail with author, local time, views and Body', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsView));
    const router = createNewsRouter();
    await router.push('/news/7');
    await router.isReady();

    const wrapper = mount(NewsView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    expect(api.getEnabledNewsDetail).toHaveBeenCalledWith('7');
    expect(wrapper.get('.news-page__title').text()).toBe('Dynamic News title');
    expect(wrapper.get('.news-page__meta').text()).toContain(
      'By Quality Integration',
    );
    expect(wrapper.get('.news-page__meta').text()).toContain(
      '2026-01-12 10:15:30',
    );
    expect(wrapper.get('.news-page__meta').text()).toContain('14,023 views');
    expect(wrapper.get('.news-page__rich-text').text()).toBe('Backend Body');
  });

  it('loads a paginated list and routes each row by News identity', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsListView));
    const router = createNewsRouter();
    await router.push('/news/list');
    await router.isReady();

    const wrapper = mount(NewsListView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: {
          NavBar: true,
          VanList: { name: 'VanList', template: '<div><slot /></div>' },
        },
      },
    });
    const list = wrapper.findComponent({ name: 'VanList' });
    list.vm.$emit('update:loading', true);
    await wrapper.vm.$nextTick();
    list.vm.$emit('load');
    await flushPromises();

    expect(api.getEnabledNewsPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 10,
    });
    expect(wrapper.findAll('.news-list-page__item')).toHaveLength(1);
    expect(wrapper.text()).toContain('Dynamic News title');
    expect(wrapper.text()).toContain('14,023 views');

    await wrapper.get('.news-list-page__item').trigger('click');
    await flushPromises();
    expect(router.currentRoute.value).toMatchObject({
      name: 'news',
      params: { id: '7' },
    });
  });

  it('continues from the next page after a refresh failure without duplicating News', async () => {
    const secondSummary = {
      ...summary,
      id: '8',
      title: 'Second News title',
    };
    api.getEnabledNewsPage
      .mockResolvedValueOnce({
        currentPage: 1,
        list: [summary],
        pageSize: 10,
        totalCount: 2,
        totalPage: 2,
      })
      .mockRejectedValueOnce(new Error('refresh unavailable'))
      .mockResolvedValueOnce({
        currentPage: 2,
        list: [secondSummary],
        pageSize: 10,
        totalCount: 2,
        totalPage: 2,
      });
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsListView));
    const router = createNewsRouter();
    await router.push('/news/list');
    await router.isReady();

    const wrapper = mount(NewsListView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: {
          NavBar: true,
          VanList: { name: 'VanList', template: '<div><slot /></div>' },
        },
      },
    });
    const list = wrapper.findComponent({ name: 'VanList' });
    list.vm.$emit('update:loading', true);
    await wrapper.vm.$nextTick();
    list.vm.$emit('load');
    await flushPromises();
    expect(api.getEnabledNewsPage).toHaveBeenCalledTimes(1);

    wrapper.findComponent({ name: 'VanPullRefresh' }).vm.$emit('refresh');
    await flushPromises();
    list.vm.$emit('load');
    await flushPromises();

    expect(api.getEnabledNewsPage).toHaveBeenNthCalledWith(3, {
      currentPage: 2,
      pageSize: 10,
    });
    expect(wrapper.findAll('.news-list-page__item')).toHaveLength(2);
    expect(wrapper.text()).toContain('Dynamic News title');
    expect(wrapper.text()).toContain('Second News title');
  });

  it('can retry a failed refresh after every News page was already loaded', async () => {
    const refreshedSummary = {
      ...summary,
      title: 'Refreshed News title',
    };
    api.getEnabledNewsPage
      .mockResolvedValueOnce({
        currentPage: 1,
        list: [summary],
        pageSize: 10,
        totalCount: 1,
        totalPage: 1,
      })
      .mockRejectedValueOnce(new Error('refresh unavailable'))
      .mockResolvedValueOnce({
        currentPage: 1,
        list: [refreshedSummary],
        pageSize: 10,
        totalCount: 1,
        totalPage: 1,
      });
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsListView));
    const router = createNewsRouter();
    await router.push('/news/list');
    await router.isReady();

    const wrapper = mount(NewsListView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();
    expect(api.getEnabledNewsPage).toHaveBeenCalledTimes(1);

    wrapper.findComponent({ name: 'VanPullRefresh' }).vm.$emit('refresh');
    await flushPromises();

    expect(
      wrapper.text().match(/Loading failed\. Tap to retry\./g),
    ).toHaveLength(1);
    await wrapper.get('.news-list-page__refresh-retry').trigger('click');
    await flushPromises();

    expect(api.getEnabledNewsPage).toHaveBeenNthCalledWith(3, {
      currentPage: 1,
      pageSize: 10,
    });
    expect(wrapper.findAll('.news-list-page__item')).toHaveLength(1);
    expect(wrapper.text()).not.toContain('Dynamic News title');
    expect(wrapper.text()).toContain('Refreshed News title');
  });

  it('distinguishes unavailable News from retryable failures', async () => {
    api.getEnabledNewsDetail.mockRejectedValue({
      response: { data: { code: 10_002 } },
    });
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(NewsView));
    const router = createNewsRouter();
    await router.push('/news/7');
    await router.isReady();

    const wrapper = mount(NewsView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    expect(wrapper.text()).toContain('This news is no longer available.');
    expect(wrapper.find('button').exists()).toBe(false);
  });
});
