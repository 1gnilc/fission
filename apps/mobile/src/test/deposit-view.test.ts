import { mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import DepositView from '#/views/fund/deposit/index.vue';

describe('deposit view', () => {
  it('keeps the reference page option and action counts', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.deposit-page__amount-option')).toHaveLength(10);
    expect(wrapper.findAll('.deposit-page__channel')).toHaveLength(5);
    expect(wrapper.findAll('.deposit-page__submit')).toHaveLength(1);
    expect(wrapper.find('input[type="number"]').exists()).toBe(false);
  });

  it('updates the selected amount, channel, and credit locally', async () => {
    const wrapper = await mountView();
    const amountOptions = wrapper.findAll('.deposit-page__amount-option');
    const channels = wrapper.findAll('.deposit-page__channel');

    expect(amountOptions[0]?.attributes('aria-pressed')).toBe('true');
    expect(channels[0]?.attributes('aria-checked')).toBe('true');

    await amountOptions[1]?.trigger('click');
    await channels[1]?.trigger('click');
    await nextTick();

    expect(amountOptions[1]?.attributes('aria-pressed')).toBe('true');
    expect(channels[1]?.attributes('aria-checked')).toBe('true');
    expect(wrapper.text()).toContain('₦10,000.00');
    expect(wrapper.text()).toContain('+₦0.00');
  });

  async function mountView() {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: DepositView, path: '/fund/deposit' }],
    });
    await router.push('/fund/deposit');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(DepositView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });
  }
});
