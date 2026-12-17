import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter, RouterView } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { PullRefresh, Swipe, SwipeItem } from 'vant';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, useHomeStore, usePreferences } from '#/stores';
import NoticeDialog from '#/views/components/notice/index.vue';
import HomeView from '#/views/home/index.vue';

const api = vi.hoisted(() => ({
  getApplicableAnnouncements: vi.fn(),
  getCustomerSupportSettings: vi.fn(),
  getEnabledBanners: vi.fn(),
  getEnabledNewsPage: vi.fn(),
}));

const bonusApi = vi.hoisted(() => ({
  getCashBonusOffer: vi.fn(),
  getCashBonusProgress: vi.fn(),
  claimCashBonus: vi.fn(),
  joinCashBonus: vi.fn(),
}));

vi.mock('#/api/core', () => api);
vi.mock('#/api/core/cash-bonus', () => bonusApi);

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

const secondAnnouncement = {
  body: '<p>Second announcement body</p>',
  id: '10',
  title: 'Second announcement title',
};

const supportSettings = {
  supportHours: '10:00 - 22:00',
  telegramBotLink: 'https://t.me/QualitySupportBot',
  telegramChannelLink: 'https://t.me/novum_channel',
  telegramSupportLink: 'https://t.me/novum_support',
};

function createHomeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { component: HomeView, name: 'home', path: '/', meta: { tabbar: true } },
      {
        component: () => import('#/views/cash-bonus/index.vue'),
        name: 'cash-bonus',
        path: '/cash-bonus',
      },
      { component: { template: '<main />' }, name: 'invite', path: '/invite' },
      { component: { template: '<main />' }, name: 'login', path: '/login' },
      {
        component: { template: '<main />' },
        name: 'cash-bonus-friends',
        path: '/cash-bonus/friends',
      },
      {
        component: { template: '<main />' },
        name: 'lottery',
        path: '/lottery',
      },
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
    bonusApi.getCashBonusOffer.mockResolvedValue({
      currency: 'NGN',
      enabled: false,
      rewardAmount: '1000000.00',
    });
    api.getEnabledBanners.mockResolvedValue(banners);
    api.getEnabledNewsPage.mockResolvedValue({
      currentPage: 1,
      list: [news],
      pageSize: 4,
      totalCount: 1,
      totalPage: 1,
    });
    api.getApplicableAnnouncements.mockResolvedValue([announcement]);
    api.getCustomerSupportSettings.mockResolvedValue(supportSettings);
  });

  it('opens the Cash Bonus after all announcements and remembers dismissal across Home visits', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    bonusApi.getCashBonusOffer.mockResolvedValue({
      currency: 'NGN',
      enabled: true,
      rewardAmount: '1250000.00',
    });
    api.getApplicableAnnouncements.mockResolvedValue([
      announcement,
      secondAnnouncement,
    ]);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    const options = {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    };
    const wrapper = mount(HomeView, options);
    await flushPromises();
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    expect(wrapper.get('.cash-bonus-promotion').text()).toContain('₦1,250,000');

    const notice = wrapper.findComponent(NoticeDialog);
    notice.vm.$emit('acknowledge');
    await nextTick();
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    notice.vm.$emit('acknowledge');
    await nextTick();
    expect(wrapper.get('dialog[open]').text()).toContain('Get Started');

    await wrapper
      .get('dialog[open] button[aria-label="Close"]')
      .trigger('click');
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    wrapper.findComponent(PullRefresh).vm.$emit('refresh');
    await flushPromises();
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    wrapper.unmount();

    const revisit = mount(HomeView, options);
    await flushPromises();
    expect(revisit.get('.cash-bonus-promotion').text()).toContain(
      'Get Started',
    );
    expect(revisit.find('dialog[open]').exists()).toBe(false);
    await revisit.get('.cash-bonus-promotion').trigger('click');
    await flushPromises();
    expect(router.currentRoute.value.name).toBe('login');
    expect(bonusApi.joinCashBonus).not.toHaveBeenCalled();
    revisit.unmount();
  });

  it('keeps the promotion available after an announcement error and remembers each account separately', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const auth = useAuthStore();
    const offer = {
      currency: 'NGN',
      enabled: true,
      rewardAmount: '1000000.00',
    };
    api.getApplicableAnnouncements.mockRejectedValueOnce(new Error('offline'));
    bonusApi.getCashBonusOffer.mockResolvedValue(offer);
    const router = createHomeRouter();
    await router.push('/');
    const i18n = await setupI18n(createApp(HomeView));
    const wrapper = mount(HomeView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();
    const close = () =>
      wrapper.get('dialog[open] button[aria-label="Close"]').trigger('click');
    async function switchAccount(invitationCode: string) {
      auth.$reset();
      bonusApi.getCashBonusProgress.mockResolvedValue({
        ...offer,
        invitationCode,
        status: 'NEW',
      });
      auth.setAccessToken('session');
      await flushPromises();
    }
    expect(wrapper.find('.home-page__announcement-state').exists()).toBe(true);
    await close();
    await switchAccount('100001');
    await close();
    await switchAccount('100002');
    await close();
    await switchAccount('100001');
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    expect(bonusApi.joinCashBonus).not.toHaveBeenCalled();
    bonusApi.joinCashBonus.mockResolvedValueOnce({
      ...offer,
      invitationCode: '100001',
      status: 'VIP',
      progress: 90,
      vipLevel: 0,
      requiredVipLevel: 1,
    });
    await wrapper.get('.cash-bonus-promotion').trigger('click');
    expect(bonusApi.joinCashBonus).toHaveBeenCalledOnce();
    await vi.waitFor(() =>
      expect(router.currentRoute.value.name).toBe('cash-bonus'),
    );
    wrapper.unmount();
  });

  it('requires review after a fast homepage claim finds changed bonus settings', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    useAuthStore().setAccessToken('current-customer-token');
    api.getApplicableAnnouncements.mockResolvedValue([]);
    const ready = {
      currency: 'NGN',
      enabled: true,
      invitationCode: '100001',
      finalInviteCount: 5,
      finalQualifiedFriendCount: 5,
      finalVipLevel: 5,
      inviteCount: 20,
      inviteVipLevel: 1,
      meetsReferralTier: true,
      progress: 100,
      qualifiedFriendCount: 20,
      referralTier: 'DIAMOND',
      requiredReferralTier: 'DIAMOND',
      requiredVipLevel: 1,
      rewardAmount: '1000000.00',
      settingsFingerprint: 'old-settings',
      status: 'READY',
    };
    const updated = {
      ...ready,
      rewardAmount: '1250000.00',
      settingsFingerprint: 'new-settings',
    };
    bonusApi.getCashBonusProgress
      .mockResolvedValueOnce(ready)
      .mockResolvedValue(updated);
    bonusApi.claimCashBonus.mockResolvedValueOnce({
      ...updated,
      outcome: 'CHANGED',
    });
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    const wrapper = mount(RouterView, {
      global: { plugins: [pinia, i18n, router], stubs: { NavBar: true } },
    });
    await flushPromises();

    expect(wrapper.get('dialog[open] .van-button').text()).toBe('Claim Bonus');
    expect(wrapper.get('.cash-bonus-promotion').text()).toContain(
      'Claim Bonus',
    );
    expect(wrapper.find('a[href="/cash-bonus/friends"]').exists()).toBe(false);
    await wrapper.get('dialog[open] .van-button').trigger('click');
    await vi.waitFor(() =>
      expect(router.currentRoute.value.name).toBe('cash-bonus'),
    );
    await flushPromises();
    expect(bonusApi.claimCashBonus).toHaveBeenCalledWith(
      'old-settings',
      expect.any(AbortSignal),
    );
    expect(wrapper.get('dialog[open]').text()).toContain(
      'Bonus details changed',
    );
    expect(
      wrapper
        .get('.cash-bonus-hero .cash-bonus-gold-button')
        .attributes('disabled'),
    ).toBeDefined();

    await wrapper.get('dialog[open] .van-button').trigger('click');
    await flushPromises();
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    expect(wrapper.get('.cash-bonus-hero').text()).toContain('₦1,250,000');
    expect(
      wrapper
        .get('.cash-bonus-hero .cash-bonus-gold-button')
        .attributes('disabled'),
    ).toBeUndefined();
    wrapper.unmount();
  });

  it('does not pull the page down while initial requests are pending', async () => {
    let finish: ((value: typeof banners) => void) | undefined;
    api.getEnabledBanners.mockReturnValueOnce(
      new Promise((resolve) => {
        finish = resolve;
      }),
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
    await nextTick();
    expect(wrapper.findComponent(PullRefresh).props('modelValue')).toBe(false);
    finish?.(banners);
    await flushPromises();
    wrapper.unmount();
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
    expect(wrapper.findAll('.home-page__article')).toHaveLength(1);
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

    notice.vm.$emit('acknowledge');
    await nextTick();
    expect(wrapper.findComponent(NoticeDialog).exists()).toBe(false);
  });

  it('acknowledges and advances through one loaded Announcement queue', async () => {
    api.getApplicableAnnouncements.mockResolvedValueOnce([
      announcement,
      secondAnnouncement,
    ]);
    const pinia = createPinia();
    setActivePinia(pinia);
    const homeStore = useHomeStore();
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

    const notice = wrapper.findComponent(NoticeDialog);
    expect(notice.props('title')).toBe(announcement.title);
    expect(homeStore.shownAnnouncementIds).toEqual([]);

    notice.vm.$emit('acknowledge');
    await nextTick();
    expect(homeStore.shownAnnouncementIds).toEqual([announcement.id]);
    expect(notice.props('modelValue')).toBe(true);
    expect(notice.props('title')).toBe(secondAnnouncement.title);

    notice.vm.$emit('acknowledge');
    await nextTick();
    expect(homeStore.shownAnnouncementIds).toEqual([
      announcement.id,
      secondAnnouncement.id,
    ]);
    expect(wrapper.findComponent(NoticeDialog).exists()).toBe(false);
    expect(api.getApplicableAnnouncements).toHaveBeenCalledTimes(1);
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
    firstVisit.findComponent(NoticeDialog).vm.$emit('acknowledge');
    await nextTick();
    firstVisit.unmount();

    const secondVisit = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(secondVisit.findComponent(NoticeDialog).exists()).toBe(false);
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

  it('shows a different Announcement ID during the same application runtime', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createHomeRouter();
    await router.push('/');
    await router.isReady();

    const firstAnnouncement = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();
    expect(
      firstAnnouncement.findComponent(NoticeDialog).props('modelValue'),
    ).toBe(true);
    firstAnnouncement.unmount();

    api.getApplicableAnnouncements.mockResolvedValue([
      {
        ...announcement,
        id: '10',
        title: 'Targeted announcement',
      },
    ]);
    const targetedAnnouncement = mount(HomeView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(
      targetedAnnouncement.findComponent(NoticeDialog).props('modelValue'),
    ).toBe(true);
    expect(
      targetedAnnouncement.findComponent(NoticeDialog).props('title'),
    ).toBe('Targeted announcement');
    expect(api.getApplicableAnnouncements).toHaveBeenCalledTimes(2);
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
      },
    });
    await flushPromises();

    await wrapper.get('.home-page__invite-action').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('invite');
    });

    await router.push('/');
    const support = wrapper.findAll('.nav-bar__tool').at(1);
    if (!support) throw new Error('Expected the shared support control');
    await support.trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('service');
    });

    await router.push('/');
    await wrapper.get('.home-page__draw').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('lottery');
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
    api.getApplicableAnnouncements.mockRejectedValue(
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
    api.getApplicableAnnouncements.mockRejectedValueOnce(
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
    expect(api.getApplicableAnnouncements).toHaveBeenCalledTimes(2);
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
    expect(
      wrapper
        .findAll('a.home-page__support-link')
        .map((link) => link.attributes('href')),
    ).toEqual([
      supportSettings.telegramSupportLink,
      supportSettings.telegramBotLink,
    ]);
    expect(wrapper.get('.home-page__support-sheet').text()).toContain(
      'If you cannot contact customer service on Telegram, follow the bot and send a message.',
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
    expect(api.getApplicableAnnouncements).toHaveBeenCalledTimes(2);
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
