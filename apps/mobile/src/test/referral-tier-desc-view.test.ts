import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import ReferralTierDescView from '#/views/team/referral-tier/desc/index.vue';

describe('referral tier description view', () => {
  it.each([
    ['gold', 'Gold', '13%', '3', 'the Regular Referral Tier'],
    ['platinum', 'Platinum', '16%', '10', 'Gold Referral Tier'],
    ['diamond', 'Diamond', '20%', '20', 'Platinum'],
  ])(
    'renders the %s referral tier copy',
    async (tier, name, rate, referrals, downgradeTarget) => {
      const wrapper = await mountView(tier);

      expect(wrapper.text()).toContain(`${name} Referral Tier Benefits:`);
      expect(wrapper.text()).toContain(rate);
      expect(wrapper.text()).toContain(
        `Invite ${referrals} valid L1 referrals who have already made a Deposit.`,
      );
      expect(wrapper.text()).toContain(`downgraded to ${downgradeTarget}`);
    },
  );

  it('preserves the exact Gold wording from the reference page', async () => {
    const wrapper = await mountView('gold');

    expect(wrapper.text()).toContain(
      'Receive a 13% Referral Tier Reward on Deposits made by L1 referrals only.',
    );
    expect(wrapper.text()).toContain(
      'Gold Referral Tier Application Requirements:',
    );
    expect(wrapper.text()).toContain(
      'their Gold Referral Tier will be canceled',
    );
    expect(wrapper.text()).not.toMatch(/membership/i);
  });

  it('falls back to Gold for an unsupported tier', async () => {
    const wrapper = await mountView('regular');

    expect(wrapper.text()).toContain('Gold Referral Tier Benefits:');
    expect(wrapper.text()).toContain('13%');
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
          path: '/team/referral-tier/desc',
        },
      ],
    });
    await router.push({ path: '/team/referral-tier/desc', query: { tier } });
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    return mount(ReferralTierDescView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });
  }
});
