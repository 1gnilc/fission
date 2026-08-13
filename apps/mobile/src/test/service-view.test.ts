import { mount } from '@vue/test-utils';
import { createApp } from 'vue';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import ServiceView from '#/views/home/service/index.vue';

describe('service view', () => {
  it('renders the service links, working hours, and contact guidance', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(ServiceView, {
      global: {
        plugins: [pinia, i18n],
        stubs: { NavBar: true },
      },
    });

    const links = wrapper.findAll('.service-page__link');
    expect(links).toHaveLength(2);
    expect(links.map((link) => link.attributes('href'))).toEqual([
      'https://t.me/Novum009',
      'https://t.me/+s_7q7ZCmhQdmZGZk',
    ]);
    expect(links.every((link) => link.attributes('target') === '_blank')).toBe(
      true,
    );
    expect(wrapper.text()).toContain('Working Hours: 10:00 - 22:00');
    expect(wrapper.text()).toContain('Service information');
  });
});
