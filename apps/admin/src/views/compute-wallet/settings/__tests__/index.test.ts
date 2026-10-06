import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, expect, it, vi } from 'vitest';

import ComputeWalletSettingPage from '../index.vue';

const api = vi.hoisted(() => ({
  getComputeWalletSetting: vi.fn(),
  updateComputeWalletSetting: vi.fn(),
}));
vi.mock('#/api', () => ({ ...api, SettingApi: { Weekdays: [] } }));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('vue-router', () => ({ onBeforeRouteLeave: vi.fn() }));
vi.mock('@vben/common-ui', () => ({
  Page: { template: '<main><slot /></main>' },
}));

beforeEach(() => {
  vi.resetAllMocks();
  api.getComputeWalletSetting.mockResolvedValue({
    earningTiers: [{ minimumBalance: '0.00', dailyEarningRate: '1.00' }],
  });
  api.updateComputeWalletSetting.mockResolvedValue(undefined);
});

async function mountSetting() {
  const wrapper = mount(ComputeWalletSettingPage, {
    global: { directives: { access: {}, loading: {} } },
  });
  await flushPromises();
  return wrapper;
}

it('adds a tier and sends canonical sorted decimal strings without UI identities', async () => {
  api.getComputeWalletSetting.mockResolvedValue({
    earningTiers: [{ minimumBalance: '200000.00', dailyEarningRate: '0.50' }],
  });
  const wrapper = await mountSetting();
  await wrapper.get('.compute-wallet-setting__form > button').trigger('click');
  const inputs = wrapper.findAll('.compute-wallet-setting__tier input');
  await inputs[2]?.setValue('0');
  await inputs[3]?.setValue('1');
  await wrapper.get('.compute-wallet-setting__actions button').trigger('click');
  await flushPromises();
  expect(api.updateComputeWalletSetting).toHaveBeenCalledExactlyOnceWith({
    earningTiers: [
      { minimumBalance: '0.00', dailyEarningRate: '1.00' },
      { minimumBalance: '200000.00', dailyEarningRate: '0.50' },
    ],
  });
  wrapper.unmount();
});

it('allows removing the last tier and saving an empty configuration', async () => {
  const wrapper = await mountSetting();
  await wrapper.get('.compute-wallet-setting__remove').trigger('click');
  await wrapper.get('.compute-wallet-setting__actions button').trigger('click');
  await flushPromises();
  expect(api.updateComputeWalletSetting).toHaveBeenCalledExactlyOnceWith({
    earningTiers: [],
  });
  wrapper.unmount();
});

it('blocks duplicate balance thresholds before submitting', async () => {
  const wrapper = await mountSetting();
  await wrapper.get('.compute-wallet-setting__form > button').trigger('click');
  const inputs = wrapper.findAll('.compute-wallet-setting__tier input');
  await inputs[2]?.setValue('0');
  await inputs[3]?.setValue('2');
  await wrapper.get('.compute-wallet-setting__actions button').trigger('click');
  await flushPromises();
  expect(api.updateComputeWalletSetting).not.toHaveBeenCalled();
  wrapper.unmount();
});
