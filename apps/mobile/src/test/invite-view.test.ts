import { flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import InviteView from '#/views/invite/index.vue';

const qrcode = vi.hoisted(() => ({
  toDataURL: vi.fn(),
}));

vi.mock('qrcode', () => ({ default: qrcode }));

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
        { component: { template: '<main />' }, name: 'home', path: '/' },
        { component: InviteView, name: 'invite', path: '/invite' },
      ],
    });
    await router.push('/invite');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(InviteView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    expect(qrcode.toDataURL).toHaveBeenCalledWith(
      expect.stringContaining('/invite?inviteCode=123456'),
      expect.objectContaining({ errorCorrectionLevel: 'H', margin: 4 }),
    );
    expect(wrapper.get('.invite-page__qr-image').attributes('src')).toBe(
      'data:image/png;base64,invite',
    );
    expect(wrapper.text()).toContain('123456');
    expect(wrapper.text()).toContain('/invite?inviteCode=123456');
    expect(wrapper.text()).not.toContain('Get Invitation Reward');
    expect(wrapper.text()).not.toContain('Invitation details');
    expect(wrapper.text()).not.toContain('Invitation Code');
    expect(wrapper.text()).not.toContain('Invitation Link');
    expect(wrapper.text()).not.toContain('Recommendation Method');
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
      'You will receive 10% of every successful deposit made by L1 referrals as a referral reward.',
      'You will receive 2% of every successful deposit made by L2 referrals as a referral reward.',
      'You will receive 1% of every successful deposit made by L3 referrals as a referral reward.',
    ]);
    expect(wrapper.text()).toContain(
      'The more users you refer, the more rewards you will receive.',
    );

    await wrapper.get('[data-copy="code"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith('123456');

    await wrapper.get('[data-copy="link"]').trigger('click');
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('/invite?inviteCode=123456'),
    );

    await router.push('/invite?inviteCode=654321');
    await flushPromises();
    expect(wrapper.text()).toContain('654321');
    expect(qrcode.toDataURL).toHaveBeenLastCalledWith(
      expect.stringContaining('/invite?inviteCode=654321'),
      expect.any(Object),
    );
  });
});
