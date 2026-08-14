import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it, vi } from 'vitest';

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

describe('team view', () => {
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
    expect(wrapper.text()).toContain('Customers with deposits');
    expect(wrapper.text()).toContain('New today');
    expect(wrapper.text()).toContain('Valid today');
    expect(wrapper.findAll('[role="tab"]')).toHaveLength(3);
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('😀*****');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Amara O.');
    expect(wrapper.get('.team-page__avatar').text()).toBe('😀');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('12/8');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('10%');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('₦1,000.00');

    await wrapper.get('#team-level-tab-2').trigger('click');
    await nextTick();
    await flushPromises();
    expect(wrapper.get('#team-level-tab-2').attributes('aria-selected')).toBe(
      'true',
    );
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Emeka A.');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Blessing N.');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('2%');
    expect(wrapper.get('[role="tabpanel"]').text()).not.toContain('Amara O.');
    expect(getTeamCustomers).toHaveBeenCalledWith(2, 1);

    await wrapper.get('[data-copy="code"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith('123456');

    await wrapper.get('[data-copy="link"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('/register?inviteCode=123456'),
    );
  });
});
