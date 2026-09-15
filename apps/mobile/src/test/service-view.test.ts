import type { ContentApi } from '#/api/core';

import { flushPromises, mount } from '@vue/test-utils';

import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import ServiceView from '#/views/home/service/index.vue';

import { setupTestI18n } from './support/setup-i18n';

const api = vi.hoisted(() => ({
  getCustomerSupportSettings: vi.fn(),
}));

vi.mock('#/api/core', () => api);

const settings: ContentApi.CustomerSupportSettings = {
  supportHours: '10:00 - 22:00',
  telegramBotLink: 'https://t.me/QualitySupportBot',
  telegramChannelLink: 'https://t.me/novum_channel',
  telegramSupportLink: 'https://t.me/novum_support',
  thirdPartySupportScriptUrl: null,
};

describe('service view', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    api.getCustomerSupportSettings.mockResolvedValue(settings);
  });

  it('renders Customer Support links, hours, and contact guidance', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupTestI18n();

    const wrapper = mount(ServiceView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    const links = wrapper.findAll('.service-page__link');
    expect(links).toHaveLength(3);
    expect(links.map((link) => link.attributes('href'))).toEqual([
      settings.telegramSupportLink,
      settings.telegramBotLink,
      settings.telegramChannelLink,
    ]);
    expect(links.every((link) => link.attributes('target') === '_blank')).toBe(
      true,
    );
    expect(wrapper.text()).toContain('Working Hours: 10:00 - 22:00');
    expect(wrapper.text()).toContain('Service information');
    expect(wrapper.text()).toContain(
      'If you cannot contact customer service on Telegram, follow the bot and send a message.',
    );
  });

  it('keeps both actions visible and independently disabled when links are absent', async () => {
    api.getCustomerSupportSettings.mockResolvedValue({
      ...settings,
      telegramBotLink: null,
      telegramChannelLink: null,
      telegramSupportLink: null,
    });
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupTestI18n();

    const wrapper = mount(ServiceView, {
      global: { plugins: [pinia, i18n], stubs: { NavBar: true } },
    });
    await flushPromises();

    const links = wrapper.findAll('.service-page__link');
    expect(links).toHaveLength(3);
    expect(
      links.every((link) => link.element instanceof HTMLButtonElement),
    ).toBe(true);
    expect(links.every((link) => link.attributes('disabled') === '')).toBe(
      true,
    );
    expect(wrapper.text()).toContain('Working Hours: 10:00 - 22:00');
  });

  it('clears stale Support values after refresh failure and allows retry', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupTestI18n();

    const wrapper = mount(ServiceView, {
      global: { plugins: [pinia, i18n], stubs: { NavBar: true } },
    });
    await flushPromises();
    expect(wrapper.findAll('a.service-page__link')).toHaveLength(3);

    api.getCustomerSupportSettings.mockRejectedValueOnce(
      new Error('support unavailable'),
    );
    wrapper.findComponent({ name: 'VanPullRefresh' }).vm.$emit('refresh');
    await flushPromises();

    expect(wrapper.text()).toContain(
      'Customer Support is temporarily unavailable.',
    );
    expect(wrapper.findAll('a.service-page__link')).toHaveLength(0);

    api.getCustomerSupportSettings.mockResolvedValueOnce(settings);
    await wrapper.get('.service-page__error button').trigger('click');
    await flushPromises();

    expect(api.getCustomerSupportSettings).toHaveBeenCalledTimes(3);
    expect(wrapper.findAll('a.service-page__link')).toHaveLength(3);
  });
});
