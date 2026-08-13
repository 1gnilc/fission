import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import DeviceFundActivityView from '#/views/market/device-fund-activity.vue';
import DeviceOrdersView from '#/views/market/device-orders.vue';

describe('market subpages', () => {
  it('shows the reference order summary and device order fields', async () => {
    const wrapper = await mountView(DeviceOrdersView, '/market/device-orders');

    expect(wrapper.get('.device-orders-page__summary').text()).toContain(
      '总收益',
    );
    expect(wrapper.get('.device-orders-page__summary').text()).toContain('₦0');
    expect(wrapper.get('.device-orders-page__order-number').text()).toBe(
      '26071517233613818',
    );
    expect(wrapper.get('.device-orders-page__status').text()).toContain(
      '进行中',
    );
    expect(wrapper.get('.device-orders-page__device-title').text()).toContain(
      '设备 1',
    );
    expect(wrapper.get('.device-orders-page__schedule').text()).toContain(
      '2027-08-03',
    );
    expect(wrapper.get('.device-orders-page__figures').text()).toContain(
      '₦3,000',
    );
    expect(wrapper.get('.device-orders-page__figures').text()).toContain(
      '₦1,350',
    );
  });

  it('shows all reference device fund activities with signed amounts', async () => {
    const wrapper = await mountView(
      DeviceFundActivityView,
      '/market/device-fund-activity?id=14',
    );

    expect(
      wrapper.findAll('.device-fund-activity-page__activity'),
    ).toHaveLength(18);
    expect(
      wrapper.findAll('.device-fund-activity-page__activity--transferOut'),
    ).toHaveLength(8);
    expect(
      wrapper.findAll('.device-fund-activity-page__activity--divide'),
    ).toHaveLength(9);
    expect(
      wrapper.findAll('.device-fund-activity-page__activity--transfer'),
    ).toHaveLength(1);
    expect(
      wrapper.findAll('.device-fund-activity-page__amount')[0]?.text(),
    ).toBe('−₦150.00');
    expect(
      wrapper.findAll('.device-fund-activity-page__amount')[17]?.text(),
    ).toBe('+₦3,000.00');
    expect(wrapper.text()).toContain('收益结算');
    expect(wrapper.text()).toContain('资金转入');
  });

  async function mountView(
    component: typeof DeviceFundActivityView | typeof DeviceOrdersView,
    path: string,
  ) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component, path: '/:pathMatch(.*)*' }],
    });
    await router.push(path);
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(component, {
      global: { plugins: [pinia, router, i18n] },
    });
  }
});
