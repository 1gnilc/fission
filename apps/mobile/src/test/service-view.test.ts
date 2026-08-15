import { flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';

import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import ServiceView from '#/views/home/service/index.vue';

const api = vi.hoisted(() => ({
  getCustomerSupportSettings: vi.fn(),
}));

vi.mock('#/api/core', () => api);

const settings = {
  supportHours: '10:00 - 22:00',
  telegramChannelLink: 'https://t.me/novum_channel',
  telegramSupportLink: 'https://t.me/novum_support',
};

describe('service view', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    api.getCustomerSupportSettings.mockResolvedValue(settings);
  });

  it('renders Customer Support links, hours, and contact guidance', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(ServiceView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true },
      },
    });
    await flushPromises();

    const links = wrapper.findAll('.service-page__link');
    expect(links).toHaveLength(2);
    expect(links.map((link) => link.attributes('href'))).toEqual([
      settings.telegramSupportLink,
      settings.telegramChannelLink,
    ]);
    expect(links.every((link) => link.attributes('target') === '_blank')).toBe(
      true,
    );
    expect(wrapper.text()).toContain('Working Hours: 10:00 - 22:00');
    expect(wrapper.text()).toContain('Service information');
  });

  it('keeps both actions visible and independently disabled when links are absent', async () => {
    api.getCustomerSupportSettings.mockResolvedValue({
      ...settings,
      telegramChannelLink: null,
      telegramSupportLink: null,
    });
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(ServiceView, {
      global: { plugins: [pinia, i18n], stubs: { NavBar: true } },
    });
    await flushPromises();

    const links = wrapper.findAll('.service-page__link');
    expect(links).toHaveLength(2);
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
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(ServiceView, {
      global: { plugins: [pinia, i18n], stubs: { NavBar: true } },
    });
    await flushPromises();
    expect(wrapper.findAll('a.service-page__link')).toHaveLength(2);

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
    expect(wrapper.findAll('a.service-page__link')).toHaveLength(2);
  });
});
