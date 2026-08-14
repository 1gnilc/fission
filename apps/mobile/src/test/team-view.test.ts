import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { PullRefresh, List as VanList } from 'vant';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getTeamCustomers, getTeamOverview } from '#/api/core';
import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import TeamView from '#/views/team/index.vue';

vi.mock('#/api/core', () => ({
  getTeamOverview: vi.fn().mockResolvedValue({
    autoTier: true,
    directRegistrationCount: '12',
    invitationCode: '123456',
    level1Count: '12',
    level2Count: '9',
    level3Count: '7',
    qualifiedDirectReferralCount: '8',
    referralTier: 'regular',
    totalTeamSize: '28',
  }),
  getTeamCustomers: vi.fn().mockImplementation((level: number) =>
    Promise.resolve({
      currentPage: 1,
      list: [
        {
          depositTotal: '1000.00',
          nickname: level === 1 ? '😀*****' : 'Emeka A.',
          phone: '+234 ******4582',
          registrationTime: '2026-08-01T00:00:00Z',
          withdrawTotal: '0.00',
        },
        {
          depositTotal: '500.00',
          nickname: level === 1 ? 'Amara O.' : 'Blessing N.',
          phone: '+234 ******4582',
          registrationTime: '2026-07-31T00:00:00Z',
          withdrawTotal: '100.00',
        },
      ],
      pageSize: 10,
      totalCount: 1,
      totalPage: 1,
    }),
  ),
}));

enableAutoUnmount(afterEach);

describe('team view', () => {
  beforeEach(() => {
    vi.mocked(getTeamOverview).mockReset().mockResolvedValue({
      autoTier: true,
      directRegistrationCount: '12',
      invitationCode: '123456',
      level1Count: '12',
      level2Count: '9',
      level3Count: '7',
      qualifiedDirectReferralCount: '8',
      referralTier: 'regular',
      totalTeamSize: '28',
    });
    vi.mocked(getTeamCustomers)
      .mockReset()
      .mockImplementation((level: number) =>
        Promise.resolve({
          currentPage: 1,
          list: [
            {
              avatarUrl: 'https://images.example.test/customer.webp',
              depositTotal: '1000.00',
              nickname: level === 1 ? '😀*****' : 'Emeka A.',
              phone: '+234 ******4582',
              qualified: level === 1 ? true : undefined,
              registrationTime: '2026-08-01T00:00:00Z',
              withdrawTotal: '0.00',
            },
            {
              depositTotal: '500.00',
              nickname: level === 1 ? 'Amara O.' : 'Blessing N.',
              phone: '+234 ******4582',
              registrationTime: '2026-07-31T00:00:00Z',
              withdrawTotal: '100.00',
            },
          ],
          pageSize: 10,
          totalCount: 2,
          totalPage: 1,
        }),
      );
  });

  it('shows invitation and team information and switches customer levels', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText },
    });

    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: TeamView, name: 'team', path: '/team' },
        {
          component: { template: '<main />' },
          name: 'register',
          path: '/register',
        },
        {
          component: { template: '<main />' },
          name: 'invite',
          path: '/invite',
        },
      ],
    });
    await router.push('/team');
    await router.isReady();
    const i18n = await setupI18n(createApp(TeamView));
    const wrapper = mount(TeamView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();
    await vi.waitFor(() => expect(getTeamOverview).toHaveBeenCalled());

    expect(wrapper.text()).toContain('Invitation information');
    expect(wrapper.text()).toContain('123456');
    expect(wrapper.text()).toContain('Team size');
    expect(wrapper.text()).toContain('Direct / qualified');
    expect(wrapper.text()).toContain('Referral tier');
    expect(wrapper.text()).toContain('Automatic tier');
    expect(wrapper.findAll('[role="tab"]')).toHaveLength(3);
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('😀*****');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Amara O.');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('12/8');
    expect(wrapper.text()).toContain('12 / 8');
    expect(wrapper.text()).toContain('Regular');
    expect(wrapper.text()).toContain('On');
    expect(wrapper.text()).not.toContain('10%');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Qualified');
    expect(wrapper.get('.team-page__avatar img').attributes('src')).toBe(
      'https://images.example.test/customer.webp',
    );
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('₦1,000.00');

    await wrapper.get('#team-level-tab-2').trigger('click');
    await nextTick();
    await flushPromises();
    expect(wrapper.get('#team-level-tab-2').attributes('aria-selected')).toBe(
      'true',
    );
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Emeka A.');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Blessing N.');
    expect(wrapper.get('[role="tabpanel"]').text()).not.toContain('2%');
    expect(wrapper.get('[role="tabpanel"]').text()).not.toContain('Qualified');
    expect(wrapper.get('[role="tabpanel"]').text()).not.toContain('Amara O.');
    expect(getTeamCustomers).toHaveBeenCalledWith(2, 1);

    await wrapper.get('[data-copy="code"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith('123456');

    await wrapper.get('[data-copy="link"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('/register?inviteCode=123456'),
    );
  });

  it('loads one member page at a time and retries without losing members', async () => {
    vi.mocked(getTeamCustomers)
      .mockResolvedValueOnce({
        currentPage: 1,
        list: [teamCustomer('Page one')],
        pageSize: 1,
        totalCount: 2,
        totalPage: 2,
      })
      .mockRejectedValueOnce(new Error('page two failed'))
      .mockResolvedValueOnce({
        currentPage: 2,
        list: [teamCustomer('Page two')],
        pageSize: 1,
        totalCount: 2,
        totalPage: 2,
      });

    const wrapper = await mountView();

    await vi.waitFor(() => expect(wrapper.text()).toContain('Page one'));
    expect(wrapper.text()).not.toContain('Page two');
    expect(wrapper.findComponent(VanList).props('finished')).toBe(false);

    wrapper.findComponent(VanList).vm.$emit('load');
    await vi.waitFor(() => {
      expect(wrapper.findComponent(VanList).props('error')).toBe(true);
    });
    expect(wrapper.text()).toContain('Page one');

    wrapper.findComponent(VanList).vm.$emit('load');
    await vi.waitFor(() => expect(wrapper.text()).toContain('Page two'));
    expect(wrapper.text()).toContain('Page one');
    expect(wrapper.findComponent(VanList).props('finished')).toBe(true);
  });

  it('keeps members when refresh fails and ignores stale level responses', async () => {
    let resolveLevelOne:
      | ((value: ReturnType<typeof teamPage>) => void)
      | undefined;
    const levelOne = new Promise<ReturnType<typeof teamPage>>((resolve) => {
      resolveLevelOne = resolve;
    });
    vi.mocked(getTeamCustomers).mockImplementation((level) => {
      if (level === 1) return levelOne;
      return Promise.resolve(teamPage('Level two'));
    });

    const wrapper = await mountView();
    await wrapper.get('#team-level-tab-2').trigger('click');
    await vi.waitFor(() => expect(wrapper.text()).toContain('Level two'));

    resolveLevelOne?.(teamPage('Stale level one'));
    await flushPromises();
    expect(wrapper.text()).toContain('Level two');
    expect(wrapper.text()).not.toContain('Stale level one');

    vi.mocked(getTeamCustomers).mockRejectedValueOnce(
      new Error('refresh failed'),
    );
    wrapper.findComponent(PullRefresh).vm.$emit('refresh');
    await flushPromises();
    expect(wrapper.text()).toContain('Level two');
  });

  it('keeps members available when Overview fails and retries it independently', async () => {
    vi.mocked(getTeamOverview)
      .mockRejectedValueOnce(new Error('overview failed'))
      .mockResolvedValueOnce({
        autoTier: true,
        directRegistrationCount: '12',
        invitationCode: '123456',
        level1Count: '12',
        level2Count: '9',
        level3Count: '7',
        qualifiedDirectReferralCount: '8',
        referralTier: 'regular',
        totalTeamSize: '28',
      });

    const wrapper = await mountView();

    await vi.waitFor(() => expect(wrapper.text()).toContain('😀*****'));
    expect(wrapper.text()).not.toContain('Invitation information');
    expect(wrapper.text()).not.toContain('Team information');

    await wrapper.get('[data-overview-retry]').trigger('click');
    await vi.waitFor(() => {
      expect(wrapper.text()).toContain('Invitation information');
    });
    expect(wrapper.text()).toContain('Team information');
  });

  async function mountView() {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: TeamView, name: 'team', path: '/team' },
        {
          component: { template: '<main />' },
          name: 'register',
          path: '/register',
        },
      ],
    });
    await router.push('/team');
    await router.isReady();
    const i18n = await setupI18n(createApp(TeamView));
    return mount(TeamView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
  }

  function teamCustomer(nickname: string) {
    return {
      depositTotal: '1000.00',
      nickname,
      phone: '+234 ******4582',
      registrationTime: '2026-08-01T00:00:00Z',
      withdrawTotal: '0.00',
    };
  }

  function teamPage(nickname: string) {
    return {
      currentPage: 1,
      list: [teamCustomer(nickname)],
      pageSize: 10,
      totalCount: 1,
      totalPage: 1,
    };
  }
});
