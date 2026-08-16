import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Swipe, SwipeItem } from 'vant';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import NoticeDialog from '#/views/components/notice/index.vue';
import HomeView from '#/views/home/index.vue';

const api = vi.hoisted(() => ({
  getCustomerSupportSettings: vi.fn(),
  getEnabledAnnouncement: vi.fn(),
  getEnabledBanners: vi.fn(),
  getEnabledNewsPage: vi.fn(),
}));

vi.mock('#/api/core', () => api);

const banners = [
  {
    id: '1',
    imageUrl: 'https://images.example.test/images/banner-1.png',
  },
  {
    id: '2',
    imageUrl: 'https://images.example.test/images/banner-2.png',
  },
];

const news = {
  coverImageUrl: 'https://images.example.test/images/news.png',
  id: '7',
  publicationTime: '2026-01-12T10:15:30Z',
  title: 'Dynamic News title',
  viewCount: '14023',
};

const announcement = {
  body: '<p><strong>Dynamic announcement body</strong></p>',
  id: '9',
  title: 'Dynamic announcement title',
};

const supportSettings = {
  supportHours: '10:00 - 22:00',
  telegramChannelLink: 'https://t.me/novum_channel',
  telegramSupportLink: 'https://t.me/novum_support',
};

function createHomeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { component: HomeView, name: 'home', path: '/' },
      { component: { template: '<main />' }, name: 'invite', path: '/invite' },
      {
        component: { template: '<main />' },
        name: 'service',
        path: '/service',
      },
      {
        component: { template: '<main />' },
        name: 'deposit',
        path: '/deposit',
      },
      {
        component: { template: '<main />' },
        name: 'withdraw',
        path: '/withdraw',
      },
      {
        component: { template: '<main />' },
        name: 'news',
        path: '/news/:id',
      },
      {
        component: { template: '<main />' },
        name: 'news-list',
        path: '/news/list',
      },
    ],
  });
}

describe('home view', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    api.getEnabledBanners.mockResolvedValue(banners);
    api.getEnabledNewsPage.mockResolvedValue({
      currentPage: 1,
      list: [news],
      pageSize: 4,
      totalCount: 1,
      totalPage: 1,
    });
    api.getEnabledAnnouncement.mockResolvedValue(announcement);
    api.getCustomerSupportSettings.mockResolvedValue(supportSettings);
  });

  it('renders independently loaded Content in the static Home layout', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const wrapper = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(api.getEnabledNewsPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 4,
    });
    expect(wrapper.findComponent(Swipe).props('autoplay')).toBe(3000);
    expect(wrapper.findAllComponents(SwipeItem)).toHaveLength(2);
    expect(wrapper.findAll('.home-page__feature')).toHaveLength(4);
    expect(wrapper.findAll('.home-page__article')).toHaveLength(4);
    expect(wrapper.text()).toContain('Dynamic News title');
    expect(wrapper.get('.home-page__news-more').text()).toBe('More');

    const notice = wrapper.findComponent(NoticeDialog);
    expect(notice.props()).toMatchObject({
      closeText: 'Close announcement',
      confirmText: 'Confirm',
      content: announcement.body,
      modelValue: true,
      title: announcement.title,
    });

    notice.vm.$emit('update:modelValue', false);
    await nextTick();
    expect(notice.props('modelValue')).toBe(false);
  });

  it('shows the Announcement only once per application runtime', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const firstVisit = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(firstVisit.findComponent(NoticeDialog).props('modelValue')).toBe(
      true,
    );
    firstVisit.unmount();

    const secondVisit = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(secondVisit.findComponent(NoticeDialog).props('modelValue')).toBe(
      false,
    );
    secondVisit.unmount();

    const reopenedPinia = createPinia();
    setActivePinia(reopenedPinia);
    const reopenedApp = mount(HomeView, {
      global: {
        plugins: [reopenedPinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(reopenedApp.findComponent(NoticeDialog).props('modelValue')).toBe(
      true,
    );
  });

  it('opens Home destinations from their existing navigation controls', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const wrapper = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: {
          NavBar: {
            template:
              '<header><slot name="title"></slot><slot name="right"></slot></header>',
          },
        },
      },
    });
    await flushPromises();

    await wrapper.get('.home-page__invite-action').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('invite');
    });

    await router.push('/');
    await wrapper.get('.home-page__service-button').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('service');
    });

    await router.push('/');
    await wrapper.get('.home-page__banner-action').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('service');
    });

    await router.push('/');
    await wrapper.get('.home-page__article').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value).toMatchObject({
        name: 'news',
        params: { id: '7' },
      });
    });

    await router.push('/');
    await wrapper.get('.home-page__news-more').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('news-list');
    });
  });

  it('keeps successful Home regions usable when other Content reads fail', async () => {
    api.getEnabledBanners.mockRejectedValue(new Error('banner unavailable'));
    api.getEnabledAnnouncement.mockRejectedValue(
      new Error('announcement unavailable'),
    );
    api.getCustomerSupportSettings.mockRejectedValue(
      new Error('support unavailable'),
    );

    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const wrapper = mount(HomeView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    expect(wrapper.text()).toContain('Dynamic News title');
    expect(wrapper.find('.home-page__banner-state').text()).toContain(
      'Temporarily unavailable',
    );
    expect(wrapper.findComponent(NoticeDialog).exists()).toBe(false);
    expect(
      wrapper.findAll('.home-page__feature')[3]?.attributes('disabled'),
    ).toBe('');
    expect(wrapper.find('.home-page__announcement-state').text()).toContain(
      'Announcement is temporarily unavailable.',
    );
  });

  it('retries failed Announcement and Support reads independently', async () => {
    api.getEnabledAnnouncement.mockRejectedValueOnce(
      new Error('announcement unavailable'),
    );
    api.getCustomerSupportSettings.mockRejectedValueOnce(
      new Error('support unavailable'),
    );
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const wrapper = mount(HomeView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    await wrapper.get('.home-page__announcement-state button').trigger('click');
    await flushPromises();
    expect(api.getEnabledAnnouncement).toHaveBeenCalledTimes(2);
    expect(wrapper.findComponent(NoticeDialog).props('title')).toBe(
      announcement.title,
    );

    const supportFeature = wrapper.findAll('.home-page__feature')[2];
    if (!supportFeature) throw new Error('Support feature was not rendered');
    await supportFeature.trigger('click');
    expect(wrapper.find('.home-page__support-state').text()).toContain(
      'Customer Support is temporarily unavailable.',
    );
    await wrapper.get('.home-page__support-state button').trigger('click');
    await flushPromises();

    expect(api.getCustomerSupportSettings).toHaveBeenCalledTimes(2);
    expect(wrapper.get('.home-page__support-hours').text()).toContain(
      supportSettings.supportHours,
    );
    expect(wrapper.get('a.home-page__support-link').attributes('href')).toBe(
      supportSettings.telegramSupportLink,
    );
  });

  it('reloads all independent Home regions on refresh', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const wrapper = mount(HomeView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    const pullRefresh = wrapper.findComponent({ name: 'VanPullRefresh' });
    pullRefresh.vm.$emit('refresh');
    await flushPromises();

    expect(api.getEnabledBanners).toHaveBeenCalledTimes(2);
    expect(api.getEnabledNewsPage).toHaveBeenCalledTimes(2);
    expect(api.getEnabledAnnouncement).toHaveBeenCalledTimes(2);
    expect(api.getCustomerSupportSettings).toHaveBeenCalledTimes(2);
  });

  it('localizes Announcement controls without translating editorial data', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const wrapper = mount(HomeView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    const notice = wrapper.findComponent(NoticeDialog);
    expect(notice.props('title')).toBe(announcement.title);
    expect(notice.props('confirmText')).toBe('确认');
    expect(notice.props('closeText')).toBe('关闭公告');
    expect(notice.props('content')).toBe(announcement.body);
  });
});
