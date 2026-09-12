import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getReferralLevelRates, getTeamOverview } from '#/api/core';
import { usePreferences } from '#/stores';
import InviteView from '#/views/invite/index.vue';

import { RouteStub } from './support/route-stub';
import { setupTestI18n } from './support/setup-i18n';

vi.mock('#/api/core', () => ({
  getReferralLevelRates: vi.fn().mockResolvedValue({
    level1Rate: '10.00',
    level2Rate: '2.00',
    level3Rate: '1.00',
  }),
  getTeamOverview: vi.fn().mockResolvedValue({ invitationCode: '123456' }),
}));

const qrcode = vi.hoisted(() => ({
  toDataURL: vi.fn(),
}));

vi.mock('qrcode', () => ({ default: qrcode }));

enableAutoUnmount((unmount) => {
  afterEach(async () => {
    unmount();
    try {
      await vi.runAllTimersAsync();
      const timerCount = vi.getTimerCount();
      if (timerCount !== 0) {
        throw new Error(`Invite view left ${timerCount} pending timer(s)`);
      }
    } finally {
      vi.useRealTimers();
    }
  });
});

describe('invite view', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
    vi.mocked(getTeamOverview).mockResolvedValue({
      autoTier: true,
      referralTier: 'REGULAR',
      currentTierRate: '0.00',
      highestTier: false,
      nextTier: 'GOLD',
      nextTierRemaining: '10',
      nextTierThreshold: 10,
      directRegistrationCount: '0',
      everDepositedCustomerCount: '12',
      invitationCode: '123456',
      level1CommissionRate: '10.00',
      level1Count: '0',
      level1TotalEarned: '0.00',
      level2CommissionRate: '2.00',
      level2Count: '0',
      level2TotalEarned: '0.00',
      level3CommissionRate: '1.00',
      level3Count: '0',
      level3TotalEarned: '0.00',
      qualifiedDirectReferralCount: '0',
      todayTeamSize: '5',
      todayNewEverDepositedCustomerCount: '3',
      totalTeamSize: '0',
    });
    vi.mocked(getReferralLevelRates).mockResolvedValue({
      level1Rate: '10.00',
      level2Rate: '2.00',
      level3Rate: '1.00',
    });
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
    expect(
      wrapper.get('[data-invite-summary="ever-deposited-customers"]').text(),
    ).toContain('Ever-deposited customers');
    expect(
      wrapper.get('[data-invite-summary="ever-deposited-customers"]').text(),
    ).toContain('12');
    expect(wrapper.get('[data-invite-summary="new-today"]').text()).toContain(
      'New today',
    );
    expect(wrapper.get('[data-invite-summary="new-today"]').text()).toContain(
      '5',
    );
    expect(
      wrapper.get('[data-invite-summary="new-ever-deposited-today"]').text(),
    ).toContain('New ever-deposited customers today');
    expect(
      wrapper.get('[data-invite-summary="new-ever-deposited-today"]').text(),
    ).toContain('3');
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
      'A 10.00% referral reward is earned from every successful deposit made by L1 referrals.',
      'A 2.00% referral reward is earned from every successful deposit made by L2 referrals.',
      'A 1.00% referral reward is earned from every successful deposit made by L3 referrals.',
    ]);
    expect(wrapper.text()).toContain('10.00%');
    expect(wrapper.text()).toContain('2.00%');
    expect(wrapper.text()).toContain('1.00%');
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

  it('keeps the ordinary router back behavior without a custom fallback', async () => {
    qrcode.toDataURL.mockResolvedValue('data:image/png;base64,invite');
    const { router, wrapper } = await mountView('/invite');
    const back = vi.spyOn(router, 'back');

    await wrapper.get('.nav-bar__back').trigger('click');

    expect(back).toHaveBeenCalledOnce();
    expect(router.currentRoute.value.name).not.toBe('team');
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
