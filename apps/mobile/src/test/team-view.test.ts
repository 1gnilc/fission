import { mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import TeamView from '#/views/team/index.vue';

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

    expect(wrapper.text()).toContain('Invitation information');
    expect(wrapper.text()).toContain('123456');
    expect(wrapper.text()).toContain('Team size');
    expect(wrapper.text()).toContain('Customers with deposits');
    expect(wrapper.findAll('[role="tab"]')).toHaveLength(3);
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Amara O.');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('10%');

    await wrapper.get('#team-level-tab-2').trigger('click');
    await nextTick();
    expect(wrapper.get('#team-level-tab-2').attributes('aria-selected')).toBe(
      'true',
    );
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('Emeka A.');
    expect(wrapper.get('[role="tabpanel"]').text()).toContain('2%');
    expect(wrapper.get('[role="tabpanel"]').text()).not.toContain('Amara O.');

    await wrapper.get('[data-copy="code"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith('123456');

    await wrapper.get('[data-copy="link"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('/invite?inviteCode=123456'),
    );
  });
});
