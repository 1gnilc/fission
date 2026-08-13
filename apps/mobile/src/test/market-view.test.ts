import { mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import MarketView from '#/views/market/index.vue';

describe('market view', () => {
  it('shows the reference device plans and supports the static plan flow', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const i18n = await setupI18n(createApp(MarketView));
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: MarketView, name: 'market', path: '/market' },
        {
          component: { template: '<main />' },
          name: 'market-device-orders',
          path: '/market/device-orders',
        },
        {
          component: { template: '<main />' },
          name: 'market-device-fund-activity',
          path: '/market/device-fund-activity',
        },
      ],
    });
    await router.push('/market');
    await router.isReady();
    const wrapper = mount(MarketView, {
      global: {
        plugins: [pinia, i18n, router],
        stubs: {
          NavBar: {
            template: '<header><slot name="right"></slot></header>',
          },
        },
      },
    });

    const plans = wrapper.findAll('.market-page__plan');
    expect(plans).toHaveLength(10);
    expect(plans[0]?.text()).toContain('Device 1');
    expect(plans[0]?.text()).not.toContain('VIP');
    expect(plans[0]?.text()).toContain('₦3,000');
    expect(plans[9]?.text()).toContain('Device 10');
    expect(plans[9]?.text()).toContain('₦5,000,000');
    expect(wrapper.findAll('.market-page__device-art img')).toHaveLength(10);

    await plans[0]?.findAll('.market-page__utility')[1]?.trigger('click');
    const transferInput = wrapper.get('.market-page__amount-input');
    expect(transferInput.attributes()).toMatchObject({
      inputmode: 'numeric',
      max: '0',
      min: '0',
      step: '1',
      type: 'number',
    });
    expect(wrapper.find('.van-stepper').exists()).toBe(false);

    const firstPlanAction = plans[0]?.get('.market-page__activate');
    expect(firstPlanAction?.text()).toContain('Join now');
    await firstPlanAction?.trigger('click');
    await nextTick();
    expect(firstPlanAction?.text()).toContain('Start work');
    await firstPlanAction?.trigger('click');
    await nextTick();
    expect(firstPlanAction?.text()).toContain('At work');
    expect(firstPlanAction?.attributes('disabled')).toBeDefined();

    await wrapper.get('.market-page__orders-button').trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value.name).toBe('market-device-orders');
    });

    await router.push('/market');
    await wrapper.findAll('.market-page__utility')[0]?.trigger('click');
    await vi.waitFor(() => {
      expect(router.currentRoute.value).toMatchObject({
        name: 'market-device-fund-activity',
        query: { id: '14' },
      });
    });
  });
});
