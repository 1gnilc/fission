import type { CashBonusApi } from '#/api/core/cash-bonus';

import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter, RouterView } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore } from '#/stores';
import BonusFriends from '#/views/cash-bonus/friends.vue';
import BonusView from '#/views/cash-bonus/index.vue';

const api = vi.hoisted(() => ({
  claimCashBonus: vi.fn(),
  getCashBonusFriends: vi.fn(),
  getCashBonusOffer: vi.fn(),
  getCashBonusProgress: vi.fn(),
  joinCashBonus: vi.fn(),
}));

vi.mock('#/api/core/cash-bonus', () => api);

const offer = {
  currency: 'NGN',
  enabled: true,
  invitationCode: '100001',
  rewardAmount: '1000000.00',
} as const;
const newProgress = { ...offer, status: 'NEW' } as const;
const vip = {
  ...offer,
  progress: 90,
  requiredVipLevel: 1,
  status: 'VIP',
  vipLevel: 0,
} satisfies CashBonusApi.Progress;
const invite = {
  ...offer,
  inviteCount: 20,
  inviteVipLevel: 1,
  nextProgress: 98,
  nextRequiredCount: 3,
  progress: 97,
  qualifiedFriendCount: 12,
  requiredVipLevel: 1,
  status: 'INVITE',
} satisfies CashBonusApi.Progress;
const ready = {
  ...offer,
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
  settingsFingerprint: 'reviewed-settings',
  status: 'READY',
} satisfies CashBonusApi.Progress;
const paid = {
  ...offer,
  enabled: false,
  ledgerId: '830026419',
  paidAmount: '1000000.00',
  paidAt: '2026-12-16T09:32:00Z',
  progress: 100,
  status: 'PAID',
} satisfies CashBonusApi.Progress;

enableAutoUnmount(afterEach);

describe('cash bonus', () => {
  beforeEach(() => vi.resetAllMocks());

  it('requires an explicit join, then shows only the VIP step returned by the server', async () => {
    api.getCashBonusProgress.mockResolvedValueOnce(newProgress);
    api.joinCashBonus.mockResolvedValueOnce(vip);
    const { wrapper } = await openBonus();
    expect(wrapper.text()).toContain('Get Started');
    expect(wrapper.find('[role="progressbar"]').exists()).toBe(false);
    expect(api.joinCashBonus).not.toHaveBeenCalled();

    await wrapper.get('.cash-bonus-gold-button').trigger('click');
    await flushPromises();

    expect(wrapper.text()).toContain('Reach VIP1');
    expect(
      wrapper.get('[role="progressbar"]').attributes('aria-valuenow'),
    ).toBe('90');
    expect(wrapper.text()).toContain('VIP0');
    expect(wrapper.text()).not.toContain('Invite friends');
    expect(wrapper.text()).not.toContain('Claim Bonus');
  });

  it('checks a lost claim response before allowing another attempt and keeps the closed receipt', async () => {
    api.getCashBonusProgress
      .mockResolvedValueOnce(ready)
      .mockRejectedValueOnce(new Error('status unavailable'))
      .mockResolvedValue(paid);
    api.claimCashBonus.mockRejectedValueOnce(new Error('connection lost'));
    const { router, wrapper } = await openBonus();
    const claim = wrapper.get('.cash-bonus-hero .cash-bonus-gold-button');
    await claim.trigger('click');
    await flushPromises();

    expect(api.claimCashBonus).toHaveBeenCalledTimes(1);
    expect(api.claimCashBonus).toHaveBeenCalledWith(
      'reviewed-settings',
      expect.any(AbortSignal),
    );
    expect(api.getCashBonusProgress).toHaveBeenCalledTimes(2);
    expect(api.getCashBonusProgress).toHaveBeenNthCalledWith(
      1,
      expect.any(AbortSignal),
      false,
    );
    expect(api.getCashBonusProgress).toHaveBeenNthCalledWith(
      2,
      expect.any(AbortSignal),
      true,
    );
    expect(wrapper.get('dialog[open]').text()).toContain(
      'Has your bonus arrived?',
    );
    expect(claim.attributes('disabled')).toBeDefined();

    await wrapper.get('dialog[open] button').trigger('click');
    await flushPromises();
    expect(api.getCashBonusProgress).toHaveBeenLastCalledWith(
      expect.any(AbortSignal),
      true,
    );
    expect(wrapper.get('dialog[open]').text()).toContain('Bonus received!');
    expect(wrapper.text()).toContain('830026419');
    expect(api.claimCashBonus).toHaveBeenCalledTimes(1);
    await wrapper.get('dialog[open] button').trigger('click');
    await router.push('/fund/ledger');
    await router.push('/cash-bonus');
    await flushPromises();
    expect(wrapper.text()).toContain('Payment details');
    expect(wrapper.find('dialog[open]').exists()).toBe(false);
    expect(wrapper.find('.cash-bonus-gold-button').exists()).toBe(false);
  });

  it('keeps an in-flight response from the previous customer out of the next session', async () => {
    let finish: ((progress: CashBonusApi.Progress) => void) | undefined;
    api.getCashBonusProgress
      .mockReturnValueOnce(
        new Promise((resolve) => {
          finish = resolve;
        }),
      )
      .mockResolvedValueOnce(vip);
    const { auth, wrapper } = await openBonus();
    auth.$reset();
    auth.setAccessToken('other-customer-token');
    await flushPromises();
    expect(wrapper.text()).toContain('Reach VIP1');

    finish?.({ ...paid, paidAmount: '9000000.00' });
    await flushPromises();
    expect(wrapper.text()).toContain('Reach VIP1');
    expect(wrapper.text()).not.toContain('830026419');
    expect(wrapper.text()).not.toContain('₦9,000,000');
  });

  it('shows the current friends target and requests another page without exposing full numbers', async () => {
    api.getCashBonusProgress.mockResolvedValue(invite);
    api.getCashBonusFriends
      .mockResolvedValueOnce({
        currentPage: 1,
        list: [
          { enabled: true, phone: '080••••2468', qualified: true, vipLevel: 5 },
        ],
        totalPage: 2,
      })
      .mockResolvedValueOnce({
        currentPage: 2,
        list: [
          {
            enabled: true,
            phone: '080••••2610',
            qualified: false,
            vipLevel: 0,
          },
        ],
        totalPage: 2,
      });
    const { wrapper } = await openBonus('/cash-bonus/friends');
    expect(wrapper.text()).toContain('VIP1 or higher');
    expect(wrapper.text()).toContain('080••••2468');
    expect(wrapper.text()).not.toContain('080••••2610');

    const loadMore = wrapper
      .findAll('button')
      .find((button) => button.text() === 'Load more');
    expect(loadMore).toBeDefined();
    await loadMore?.trigger('click');
    await flushPromises();
    expect(api.getCashBonusFriends).toHaveBeenLastCalledWith(
      2,
      10,
      expect.any(AbortSignal),
    );
    expect(wrapper.text()).toContain('080••••2610');
    expect(wrapper.text()).toContain('Not yet');
    expect(wrapper.text()).not.toContain('Load more');
  });

  it.each(['FINAL', 'READY'] as const)(
    'shows the actual count on the friends page at %s without claiming',
    async (status) => {
      api.getCashBonusProgress.mockResolvedValue({
        ...ready,
        status,
        progress: status === 'FINAL' ? 99 : 100,
        meetsReferralTier: status === 'READY',
        finalQualifiedFriendCount: 8,
      });
      api.getCashBonusFriends.mockResolvedValue({
        currentPage: 1,
        list: Array.from({ length: 8 }, (_, index) => ({
          enabled: true,
          phone: `+234 ******100${index}`,
          qualified: true,
          vipLevel: 5,
        })),
        totalPage: 1,
      });
      const { wrapper } = await openBonus();
      expect(wrapper.text().includes('5 / 5')).toBe(status === 'FINAL');
      await wrapper.get('a[href="/cash-bonus/friends"]').trigger('click');
      await flushPromises();
      expect(wrapper.get('.cash-bonus-friends__summary dd').text()).toBe('8');
      expect(wrapper.findAll('.cash-bonus-friends__list li')).toHaveLength(8);
      expect(wrapper.text()).toContain('VIP5 or higher');
      expect(api.claimCashBonus).not.toHaveBeenCalled();
    },
  );
});

async function openBonus(path = '/cash-bonus') {
  const pinia = createPinia();
  setActivePinia(pinia);
  const auth = useAuthStore();
  auth.setAccessToken('original-customer-token');
  const empty = { template: '<main />' };
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { component: BonusView, name: 'cash-bonus', path: '/cash-bonus' },
      {
        component: BonusFriends,
        name: 'cash-bonus-friends',
        path: '/cash-bonus/friends',
      },
      { component: empty, name: 'home', path: '/' },
      { component: empty, name: 'market', path: '/market' },
      { component: empty, name: 'ledger', path: '/fund/ledger' },
      { component: empty, name: 'invite', path: '/invite' },
      {
        component: empty,
        name: 'referral-tier-desc',
        path: '/team/referral-tier/desc',
      },
    ],
  });
  await router.push(path);
  const i18n = await setupI18n(createApp({}));
  const wrapper = mount(RouterView, {
    attachTo: document.body,
    global: { plugins: [pinia, router, i18n], stubs: { NavBar: true } },
  });
  await flushPromises();
  return { auth, router, wrapper };
}
