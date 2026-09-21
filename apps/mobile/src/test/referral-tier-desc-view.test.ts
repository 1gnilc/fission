import type { TeamOverview } from '#/api/core';

import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getReferralTierRules, getTeamOverview } from '#/api/core';
import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import ReferralTierDescView from '#/views/team/referral-tier/desc/index.vue';

vi.mock('#/api/core', () => ({
  getReferralTierRules: vi.fn(),
  getTeamOverview: vi.fn(),
  ReferralApi: {
    Tiers: ['REGULAR', 'GOLD', 'PLATINUM', 'DIAMOND'],
  },
}));

enableAutoUnmount(afterEach);

const TEAM_OVERVIEW = {
  autoTier: true,
  currentTierRate: '13.00',
  everDepositedCustomerCount: '4',
  directRegistrationCount: '4',
  highestTier: false,
  invitationCode: '123456',
  level1CommissionRate: '10.00',
  level1Count: '4',
  level1TotalEarned: '0.00',
  level2CommissionRate: '2.00',
  level2Count: '0',
  level2TotalEarned: '0.00',
  level3CommissionRate: '1.00',
  level3Count: '0',
  level3TotalEarned: '0.00',
  nextTier: 'PLATINUM',
  nextTierRemaining: '6',
  nextTierThreshold: '10',
  qualifiedDirectReferralCount: '4',
  referralTier: 'GOLD',
  todayTeamSize: '0',
  todayNewEverDepositedCustomerCount: '0',
  totalTeamSize: '4',
} satisfies TeamOverview;

describe('referral tier description view', () => {
  beforeEach(() => {
    vi.mocked(getReferralTierRules).mockResolvedValue([
      { rate: '0.00', threshold: '0', tier: 'REGULAR' },
      { rate: '13.00', threshold: '3', tier: 'GOLD' },
      { rate: '16.00', threshold: '10', tier: 'PLATINUM' },
      { rate: '20.00', threshold: '20', tier: 'DIAMOND' },
    ]);
    vi.mocked(getTeamOverview).mockResolvedValue(TEAM_OVERVIEW);
  });

  it.each([
    ['gold', 'Gold', '13.00%', '3'],
    ['platinum', 'Platinum', '16.00%', '10'],
    ['diamond', 'Diamond', '20.00%', '20'],
  ])(
    'projects the %s Referral Tier rule',
    async (tier, name, rate, referrals) => {
      const wrapper = await mountView(tier);
      await vi.waitFor(() => expect(getReferralTierRules).toHaveBeenCalled());

      expect(wrapper.get('.referral-tier-desc-page__tier-name').text()).toBe(
        name,
      );
      expect(
        wrapper
          .findAll('.referral-tier-desc-page__metric-value')
          .map((metric) => metric.text()),
      ).toEqual([rate, referrals]);
    },
  );

  it('shows every committed tier in fixed order with status and progress', async () => {
    const wrapper = await mountView('gold');
    await vi.waitFor(() => expect(getTeamOverview).toHaveBeenCalled());

    const tiers = wrapper.findAll('[data-tier-status]');
    expect(tiers.map((item) => item.attributes('data-tier-status'))).toEqual([
      'reached',
      'current',
      'unreached',
      'unreached',
    ]);
    expect(tiers.map((item) => item.text())).toEqual([
      expect.stringContaining('Regular'),
      expect.stringContaining('Gold'),
      expect.stringContaining('Platinum'),
      expect.stringContaining('Diamond'),
    ]);
    expect(tiers[0]?.text()).toContain('0.00%');
    expect(tiers[1]?.text()).toContain('13.00%');
    expect(tiers[2]?.text()).toContain('4 / 10');
    expect(tiers[3]?.text()).toContain('4 / 20');
    expect(wrapper.text()).toContain('Only qualified direct referrals');
    expect(wrapper.text()).toContain('never decreases automatically');
  });

  it('keeps zero-referral progress valid with serialized thresholds', async () => {
    vi.mocked(getTeamOverview).mockResolvedValue({
      ...TEAM_OVERVIEW,
      currentTierRate: '0.00',
      nextTier: 'GOLD',
      nextTierRemaining: '3',
      nextTierThreshold: '3',
      qualifiedDirectReferralCount: '0',
      referralTier: 'REGULAR',
    });
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});

    try {
      const wrapper = await mountView('gold');
      await vi.waitFor(() => expect(getTeamOverview).toHaveBeenCalled());

      expect(wrapper.find('[data-tier-status="current"]').text()).toContain(
        '0 / 0',
      );
      expect(
        warn.mock.calls.some(([message]) =>
          String(message).includes(
            'validator check failed for prop "percentage"',
          ),
        ),
      ).toBe(false);
    } finally {
      warn.mockRestore();
    }
  });

  it('switches the selected tier while keeping its committed rule projection', async () => {
    const wrapper = await mountView('gold');
    const requestCount = vi.mocked(getReferralTierRules).mock.calls.length;
    const platinum = wrapper.findAll('.referral-tier-desc-page__tab').at(1);
    if (!platinum) throw new Error('Expected Platinum selector');
    await platinum.trigger('click');
    await flushPromises();
    expect(wrapper.get('.referral-tier-desc-page__tier-name').text()).toBe(
      'Platinum',
    );
    expect(
      wrapper
        .findAll('.referral-tier-desc-page__metric-value')
        .map((value) => value.text()),
    ).toEqual(['16.00%', '10']);
    expect(getReferralTierRules).toHaveBeenCalledTimes(requestCount);
  });

  it('falls back to Gold for an unsupported tier', async () => {
    const wrapper = await mountView('regular');
    await vi.waitFor(() => expect(getReferralTierRules).toHaveBeenCalled());

    expect(wrapper.text()).toContain('Gold Referral Tier Benefits:');
    expect(wrapper.text()).toContain('13.00%');
  });

  async function mountView(tier: string) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          component: ReferralTierDescView,
          name: 'referral-tier-desc',
          path: '/team/referral-tier/desc',
        },
      ],
    });
    await router.push({ path: '/team/referral-tier/desc', query: { tier } });
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(ReferralTierDescView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();
    return wrapper;
  }
});
