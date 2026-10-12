import type { ComputeWallet } from '#/api/core';

import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import {
  Dialog,
  NumberKeyboard,
  PasswordInput,
  Popup,
  PullRefresh,
} from 'vant';
import { afterEach, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import EarningTierSheet from '#/views/fund/compute-wallet/components/earning-tier-sheet.vue';
import ComputeWalletView from '#/views/fund/compute-wallet/index.vue';
const api = vi.hoisted(() => ({
  getComputeWallet: vi.fn(),
  getComputeWalletRecords: vi.fn(),
  getCustomerUserInfo: vi.fn(),
  storeInComputeWallet: vi.fn(),
  takeOutComputeWallet: vi.fn(),
}));
vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  ...api,
}));
enableAutoUnmount(afterEach);
async function mountView(walletOverrides: Partial<ComputeWallet> = {}) {
  vi.resetAllMocks();
  const pinia = createPinia();
  setActivePinia(pinia);
  usePreferences().setLocale('en-US');
  useAuthStore().setAccessToken('test');
  api.getCustomerUserInfo.mockResolvedValue({
    balance: '1000.123456',
    dialCode: '234',
    phone: '8012345678',
    nickname: 'Amina',
    paymentPasswordSet: true,
  });
  api.getComputeWallet.mockResolvedValue({
    balance: '500.25',
    earningTotal: '20.10',
    dailyEarningRate: '1.00',
    earningTiers: [
      { minimumBalance: '0.00', dailyEarningRate: '1.00' },
      { minimumBalance: '200000.00', dailyEarningRate: '2.00' },
    ],
    currentTierMinimumBalance: '0.00',
    timeZone: 'Africa/Lagos',
    ...walletOverrides,
  });
  api.getComputeWalletRecords.mockResolvedValue({
    list: [],
    currentPage: 1,
    totalPage: 0,
    totalCount: 0,
    pageSize: 10,
  });
  api.storeInComputeWallet.mockResolvedValue(null);
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/fund/compute-wallet', component: ComputeWalletView },
      {
        path: '/security/payment-password',
        name: 'security-payment-password',
        component: { template: '<div />' },
      },
    ],
  });
  await router.push('/fund/compute-wallet');
  await router.isReady();
  const wrapper = mount(ComputeWalletView, {
    global: {
      plugins: [pinia, router, await setupI18n(createApp({}))],
      stubs: { NavBar: true, teleport: true },
    },
  });
  await flushPromises();
  return wrapper;
}
it('validates amounts before requesting a PIN and submits after the sixth digit', async () => {
  const wrapper = await mountView();
  await wrapper.get('.compute-wallet__actions button').trigger('click');
  await flushPromises();
  await wrapper.get('input[name="amount"]').setValue('1.001');
  await wrapper.get('form').trigger('submit');
  await flushPromises();
  expect(wrapper.getComponent(Dialog).props('show')).toBe(false);
  expect(api.storeInComputeWallet).not.toHaveBeenCalled();
  await wrapper.get('.compute-wallet__all').trigger('click');
  await wrapper.get('form').trigger('submit');
  await flushPromises();
  expect(wrapper.getComponent(Dialog).props('show')).toBe(true);
  wrapper.getComponent(NumberKeyboard).vm.$emit('update:modelValue', '12345');
  await flushPromises();
  expect(api.storeInComputeWallet).not.toHaveBeenCalled();
  wrapper.getComponent(NumberKeyboard).vm.$emit('update:modelValue', '123456');
  await flushPromises();
  expect(api.storeInComputeWallet).toHaveBeenCalledExactlyOnceWith({
    amount: '1000.12',
    paymentPassword: '123456',
  });
  expect(wrapper.getComponent(Popup).props('show')).toBe(false);
  expect(wrapper.getComponent(PasswordInput).props('value')).toBe('');
});
it('explains zero earnings when no tier is configured without marking a current tier', async () => {
  const wrapper = await mountView({
    earningTiers: [],
    currentTierMinimumBalance: null,
    dailyEarningRate: '0.00',
  });
  await wrapper.get('button[aria-label="View earning tiers"]').trigger('click');
  await flushPromises();
  expect(wrapper.get('.compute-wallet__rate-button').text()).toContain('0.00');
  expect(wrapper.get('.compute-wallet__metric--estimate dd').text()).toBe(
    '₦0.00',
  );
  expect(wrapper.get('.earning-tier-sheet__empty').text()).toContain(
    'daily rate is 0%',
  );
  expect(wrapper.findAll('.earning-tier')).toHaveLength(0);
});
it('estimates earnings from the displayed balance and rate, updating after a refresh', async () => {
  const wrapper = await mountView({
    balance: '6213.03',
    dailyEarningRate: '3.50',
  });
  expect(wrapper.get('.compute-wallet__metric--estimate dd').text()).toBe(
    '₦217.46',
  );
  api.getComputeWallet.mockResolvedValueOnce({
    balance: '1500.37',
    earningTotal: '20.10',
    dailyEarningRate: '2.00',
    earningTiers: [
      { minimumBalance: '0.00', dailyEarningRate: '1.00' },
      { minimumBalance: '1000.00', dailyEarningRate: '2.00' },
    ],
    currentTierMinimumBalance: '1000.00',
    timeZone: 'Africa/Lagos',
  });
  wrapper.getComponent(PullRefresh).vm.$emit('refresh');
  await flushPromises();
  expect(wrapper.get('.compute-wallet__rate-button').text()).toContain('2.00');
  expect(wrapper.get('.compute-wallet__metric--estimate dd').text()).toBe(
    '₦30.01',
  );
});
it('opens the configured tiers from the current rate and marks the server-selected tier', async () => {
  const wrapper = await mountView();
  await wrapper.get('button[aria-label="View earning tiers"]').trigger('click');
  await flushPromises();
  expect(wrapper.get('.earning-tier-sheet').text()).toContain('Earning tiers');
  expect(wrapper.findAll('.earning-tier')).toHaveLength(2);
  expect(wrapper.get('.earning-tier--current').text()).toContain(
    'Current tier',
  );
  expect(wrapper.get('.earning-tier--current').text()).toContain('1.00');
  expect(wrapper.findAll('.earning-tier')[1]?.text()).toContain('₦200,000.00');
  expect(wrapper.findAll('.earning-tier')[0]?.text()).toContain('₦199,999.99');
  await wrapper.get('.earning-tier-sheet__close').trigger('click');
  await flushPromises();
  expect(wrapper.getComponent(EarningTierSheet).props('show')).toBe(false);
});
it('clears and closes PIN verification after a failed transfer while retaining the amount', async () => {
  const wrapper = await mountView();
  api.storeInComputeWallet.mockRejectedValueOnce(new Error('Rejected'));
  await wrapper.get('.compute-wallet__actions button').trigger('click');
  await flushPromises();
  await wrapper.get('input[name="amount"]').setValue('10.25');
  await wrapper.get('form').trigger('submit');
  await flushPromises();
  wrapper.getComponent(NumberKeyboard).vm.$emit('update:modelValue', '123456');
  await flushPromises();
  expect(wrapper.get('input[name="amount"]').element).toHaveProperty(
    'value',
    '10.25',
  );
  expect(wrapper.getComponent(PasswordInput).props('value')).toBe('');
  expect(wrapper.getComponent(Dialog).props('show')).toBe(false);
  expect(wrapper.getComponent(NumberKeyboard).props('show')).toBe(false);
  expect(wrapper.getComponent(Popup).props('show')).toBe(true);
  expect(wrapper.get('[role="alert"]').text()).toContain(
    'Reopen this wallet and check your records',
  );
});
it('cancelling PIN entry preserves the amount without sending or retaining the password', async () => {
  const wrapper = await mountView();
  await wrapper.get('.compute-wallet__actions button').trigger('click');
  await flushPromises();
  await wrapper.get('input[name="amount"]').setValue('10.25');
  await wrapper.get('form').trigger('submit');
  await flushPromises();
  wrapper.getComponent(NumberKeyboard).vm.$emit('update:modelValue', '123');
  await flushPromises();
  wrapper.getComponent(Dialog).vm.$emit('cancel');
  await flushPromises();
  expect(api.storeInComputeWallet).not.toHaveBeenCalled();
  expect(wrapper.getComponent(PasswordInput).props('value')).toBe('');
  expect(wrapper.getComponent(NumberKeyboard).props('show')).toBe(false);
  expect(wrapper.get('input[name="amount"]').element).toHaveProperty(
    'value',
    '10.25',
  );
});
