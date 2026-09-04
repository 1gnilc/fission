import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { AxiosError } from 'axios';
import { createPinia, setActivePinia } from 'pinia';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import DepositView from '#/views/fund/deposit/index.vue';

const financeApi = vi.hoisted(() => ({
  getDepositCatalog: vi.fn(),
  initiateDeposit: vi.fn(),
}));

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  ...financeApi,
}));

vi.mock('vant', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vant')>()),
  showToast: vi.fn(),
}));

vi.mock('vant/es', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vant/es')>()),
  showToast: vi.fn(),
}));

const amounts = [
  '3000.00',
  '10000.00',
  '30000.00',
  '90000.00',
  '250000.00',
  '800000.00',
  '2000000.00',
  '3000000.00',
  '4000000.00',
  '5000000.00',
].map((amount) => ({
  amount,
  channels: Array.from({ length: 5 }, (_, index) => ({
    id: `${index + 1}`,
    title: `Pay ${index + 1}`,
  })),
  gift: '0.00',
}));

enableAutoUnmount(afterEach);

describe('deposit view', () => {
  beforeEach(() => {
    financeApi.getDepositCatalog.mockReset().mockResolvedValue({ amounts });
    financeApi.initiateDeposit.mockReset();
  });

  it('keeps the reference page option and action counts', async () => {
    const { wrapper } = await mountView();

    const records = wrapper.get('.deposit-page__records');
    expect(records.attributes('href')).toBe('/fund/deposit/records');
    expect(records.attributes('aria-label')).toBe('Deposit records');
    expect(records.text()).toBe('');
    expect(records.find('.van-icon-records-o').exists()).toBe(true);
    expect(wrapper.findAll('.deposit-page__amount-option')).toHaveLength(10);
    expect(wrapper.findAll('.deposit-page__channel')).toHaveLength(5);
    expect(wrapper.findAll('.deposit-page__submit')).toHaveLength(1);
    expect(wrapper.find('input[type="number"]').exists()).toBe(false);
  });

  it('updates the selected amount, channel, and credit locally', async () => {
    const { wrapper } = await mountView();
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

  it('opens the completed Deposit detail when initiation observes an early callback', async () => {
    financeApi.initiateDeposit.mockResolvedValue({
      status: 'PAID',
      transactionNo: 'PT20260814010203004000000',
    });
    const { router, wrapper } = await mountView();

    await wrapper.get('.deposit-page__submit').trigger('submit');
    await flushPromises();

    expect(router.currentRoute.value.name).toBe('deposit-records');
    expect(router.currentRoute.value.query).toEqual({
      transactionNo: 'PT20260814010203004000000',
    });
  });

  it('directs a transport-unknown result to Deposit history without retrying', async () => {
    financeApi.initiateDeposit.mockRejectedValue(
      new AxiosError('Network Error', 'ERR_NETWORK'),
    );
    const { router, wrapper } = await mountView();

    await wrapper.get('.deposit-page__submit').trigger('submit');
    await flushPromises();

    expect(financeApi.initiateDeposit).toHaveBeenCalledTimes(1);
    expect(router.currentRoute.value.name).toBe('deposit-records');
    expect(router.currentRoute.value.query).toEqual({});
  });

  it('refreshes stale catalog data and keeps an error state after a rejected initiation', async () => {
    financeApi.initiateDeposit.mockRejectedValue(new Error('rejected'));
    const { wrapper } = await mountView();

    await wrapper.get('.deposit-page__submit').trigger('submit');
    await flushPromises();

    expect(financeApi.getDepositCatalog).toHaveBeenCalledTimes(2);
    expect(wrapper.find('.van-notice-bar').exists()).toBe(true);
    expect(
      wrapper.get('.deposit-page__submit').attributes('disabled'),
    ).toBeUndefined();
  });

  it('opens refreshed Deposit history after returning from the Provider', async () => {
    const { router } = await mountView('/fund/deposit?paymentReturn=1');

    expect(financeApi.getDepositCatalog).not.toHaveBeenCalled();
    expect(router.currentRoute.value.name).toBe('deposit-records');
    expect(router.currentRoute.value.query).toEqual({});
  });

  async function mountView(path = '/fund/deposit') {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    vi.spyOn(useAuthStore(), 'getUserInfo').mockResolvedValue({
      dialCode: '234',
      nickname: 'Amina',
      paymentPasswordSet: true,
      phone: '8012345678',
    });
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          component: DepositView,
          name: 'deposit',
          path: '/fund/deposit',
        },
        {
          component: { template: '<main />' },
          name: 'deposit-records',
          path: '/fund/deposit/records',
        },
      ],
    });
    await router.push(path);
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(DepositView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: {
          NavBar: { template: '<nav><slot name="right" /></nav>' },
        },
      },
    });
    await flushPromises();
    return { router, wrapper };
  }
});
