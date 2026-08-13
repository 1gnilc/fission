import { mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Swipe, SwipeItem } from 'vant';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import NoticeDialog from '#/views/components/notice/index.vue';
import HomeView from '#/views/home/index.vue';

describe('home view', () => {
  it('renders the reference homepage sections with a Vant carousel', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));

    const wrapper = mount(HomeView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true },
      },
    });

    expect(wrapper.findComponent(Swipe).props('autoplay')).toBe(3000);
    expect(wrapper.findAllComponents(SwipeItem)).toHaveLength(4);
    expect(wrapper.findAll('.home-page__feature')).toHaveLength(4);
    expect(wrapper.findAll('.home-page__article')).toHaveLength(4);
    expect(wrapper.text()).toContain('Deposit');
    expect(wrapper.text()).toContain('News');

    const notice = wrapper.findComponent(NoticeDialog);
    expect(notice.props('modelValue')).toBe(true);
    const noticeContent = notice.props('content');
    expect(noticeContent).toContain('Welcome to Novum!');
    expect(noticeContent).toContain(
      'VIP3: Deposit 30,000 Naira, earn 11,111 Naira daily.',
    );
    expect(noticeContent.match(/target="_self"/g)).toHaveLength(2);
    expect(noticeContent).toContain('color: rgb(0, 176, 240)');

    notice.vm.$emit('update:modelValue', false);
    await nextTick();
    expect(notice.props('modelValue')).toBe(false);
  });

  it('opens home destinations from their navigation controls', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp(HomeView));
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: HomeView, name: 'home', path: '/' },
        {
          component: { template: '<main />' },
          name: 'invite',
          path: '/invite',
        },
        {
          component: { template: '<main />' },
          name: 'service',
          path: '/service',
        },
        {
          component: { template: '<main />' },
          name: 'news',
          path: '/news',
        },
        {
          component: { template: '<main />' },
          name: 'news-list',
          path: '/news/list',
        },
      ],
    });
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
      expect(router.currentRoute.value.name).toBe('news');
    });

    await router.push('/');
    await wrapper.get('.home-page__news-more').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('news-list');
    });
  });

  it('localizes the notice controls without translating rich text data', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const i18n = await setupI18n(createApp(HomeView));

    const wrapper = mount(HomeView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true, RouterLink: true },
      },
    });
    const notice = wrapper.findComponent(NoticeDialog);

    expect(notice.props('title')).toBe('公告');
    expect(notice.props('confirmText')).toBe('确认');
    expect(notice.props('content')).toContain('Welcome to Novum!');
    expect(notice.props('content')).not.toContain('欢迎来到 Novum');
  });
});
