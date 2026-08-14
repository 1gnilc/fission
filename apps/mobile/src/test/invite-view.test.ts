import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { usePreferences } from '#/stores';
import InviteView from '#/views/invite/index.vue';

import { RouteStub } from './support/route-stub';
import { setupTestI18n } from './support/setup-i18n';

vi.mock('#/api/core', () => ({
  getTeamOverview: vi.fn().mockResolvedValue({ invitationCode: '123456' }),
}));

const qrcode = vi.hoisted(() => ({
  toDataURL: vi.fn(),
}));

vi.mock('qrcode', () => ({ default: qrcode }));

enableAutoUnmount(afterEach);

describe('invite view', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('generates an invitation QR code and copies invitation details', async () => {
    qrcode.toDataURL.mockResolvedValue('data:image/png;base64,invite');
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
        { component: RouteStub, name: 'home', path: '/' },
        {
          component: RouteStub,
          name: 'register',
          path: '/register',
        },
        { component: InviteView, name: 'invite', path: '/invite' },
      ],
    });
    await router.push('/invite');
    await router.isReady();
    const i18n = await setupTestI18n();
    const wrapper = mount(InviteView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(qrcode.toDataURL).toHaveBeenCalledWith(
      expect.stringContaining('/register?inviteCode=123456'),
      expect.objectContaining({ errorCorrectionLevel: 'H', margin: 4 }),
    );
    expect(wrapper.get('.invite-page__qr-image').attributes('src')).toBe(
      'data:image/png;base64,invite',
    );
    expect(wrapper.text()).toContain('123456');
    expect(wrapper.text()).toContain('/register?inviteCode=123456');
    expect(wrapper.text()).not.toContain('Get Invitation Reward');
    expect(wrapper.text()).not.toContain('Invitation details');
    expect(wrapper.text()).not.toContain('Invitation Code');
    expect(wrapper.text()).not.toContain('Invitation Link');
    expect(wrapper.text()).not.toContain('Referral Commission:');
    expect(wrapper.text()).toContain('You can share this job with more people');
    expect(wrapper.text()).toContain('through various social media platforms.');
    expect(wrapper.text()).toContain("One person's ability is limited, but if");
    expect(wrapper.text()).toContain('100 or 1000 people join you,');
    expect(wrapper.text()).toContain(
      'your earnings will increase dramatically.',
    );
    expect(wrapper.text()).toContain(
      'Take action and build your own team here.',
    );
    expect(
      wrapper
        .findAll('.invite-page__commission-item')
        .map((item) => item.attributes('aria-label')),
    ).toEqual([
      'A referral reward is earned from every successful deposit made by L1 referrals.',
      'A referral reward is earned from every successful deposit made by L2 referrals.',
      'A referral reward is earned from every successful deposit made by L3 referrals.',
    ]);
    expect(wrapper.text()).not.toMatch(/(?:10|2|1)%/u);
    expect(wrapper.text()).toContain(
      'The more users you refer, the more rewards you will receive.',
    );

    await wrapper.get('[data-copy="code"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith('123456');

    await wrapper.get('[data-copy="link"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('/register?inviteCode=123456'),
    );
  });

  it('returns to Team when opened without valid in-app history', async () => {
    qrcode.toDataURL.mockResolvedValue('data:image/png;base64,invite');
    const { router, wrapper } = await mountView('/invite');

    await wrapper.get('.nav-bar__back').trigger('click');

    await expect.poll(() => router.currentRoute.value.name).toBe('team');
  });

  it('returns to the previous in-app page when history is available', async () => {
    qrcode.toDataURL.mockResolvedValue('data:image/png;base64,invite');
    const { router, wrapper } = await mountView('/', '/invite');

    await wrapper.get('.nav-bar__back').trigger('click');

    await expect.poll(() => router.currentRoute.value.name).toBe('home');
  });

  async function mountView(...paths: string[]) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: RouteStub, name: 'home', path: '/' },
        {
          component: RouteStub,
          name: 'register',
          path: '/register',
        },
        { component: RouteStub, name: 'team', path: '/team' },
        { component: InviteView, name: 'invite', path: '/invite' },
      ],
    });
    if (paths.length === 1) {
      await router.push(paths[0] ?? '/invite');
    } else {
      const [previousPath = '/', currentPath = '/invite'] = paths;
      await router.push(previousPath);
      await router.push({ path: currentPath, state: { back: previousPath } });
    }
    await router.isReady();
    const i18n = await setupTestI18n();
    const wrapper = mount(InviteView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });
    await flushPromises();
    return { router, wrapper };
  }
});
