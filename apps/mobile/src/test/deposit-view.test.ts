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

const amounts = ['3000.00', '10000.00'].map((amount) => ({
  amount,
  channels: Array.from({ length: 2 }, (_, index) => ({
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

  it('links to Deposit history and accepts only catalog amounts', async () => {
    const { wrapper } = await mountView();

    const records = wrapper.get('.deposit-page__records');
    expect(records.attributes('href')).toBe('/fund/deposit/records');
    expect(records.attributes('aria-label')).toBe('Deposit records');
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

  it('发起响应已为 PAID 时跳记录页并定位该交易', async () => {
    // 直接返回已支付状态模拟回调先于发起响应；路由目标是记录页并携带交易定位条件。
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

  it('发起请求无响应时先查充值记录，不自动重新创建', async () => {
    // AxiosError 不含 response，仅说明未收到响应；调用次数断言防止以此触发第二次建单。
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

  it('发起异常后更新可用目录并保留提交错误提示', async () => {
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

  it('从 Provider 返回后进入记录页核对结果', async () => {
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
      balance: '0.00',
      currency: 'NGN',
      depositTotal: '0.00',
      invitationCode: '123456',
      withdrawTotal: '0.00',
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
