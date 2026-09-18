import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { AxiosError } from 'axios';
import { createPinia, setActivePinia } from 'pinia';
import { Dialog, NumberKeyboard, PasswordInput } from 'vant';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import WithdrawView from '#/views/fund/withdraw/index.vue';

const financeApi = vi.hoisted(() => ({
  getCustomerUserInfo: vi.fn(),
  getWithdrawalAccount: vi.fn(),
  getWithdrawalConfig: vi.fn(),
  submitWithdrawal: vi.fn(),
}));

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  ...financeApi,
}));

describe('withdraw view', () => {
  it('links to Withdrawal history and accepts only configured amounts', async () => {
    const wrapper = await mountView();

    const records = wrapper.get('.withdraw-page__records');
    expect(records.attributes('href')).toBe('/fund/withdraw/records');
    expect(records.attributes('aria-label')).toBe('Withdrawal records');
    expect(wrapper.find('input[type="number"]').exists()).toBe(false);
  });

  it('按可用整数提现金额预览手续费与净额', async () => {
    const wrapper = await mountView();
    const amountOptions = wrapper.findAll('.withdraw-page__amount-option');

    expect(amountOptions[0]?.attributes('aria-pressed')).toBe('true');
    expect(amountOptions[1]?.attributes('disabled')).toBeDefined();
    expect(wrapper.text()).toContain('₦1,000');
    expect(wrapper.text()).toContain('25%');
    expect(wrapper.text()).toContain('₦250');
    expect(wrapper.text()).toContain('₦750');
  });

  it('整数提现规则不截断账户余额的小数', async () => {
    // 提现选项使用整数，但账户余额夹具特意带 0.25，防止显示层误套用整数规则。
    const wrapper = await mountView('1000.25');

    expect(wrapper.get('.withdraw-page__balance-value').text()).toBe(
      '₦1,000.25',
    );
  });

  it('输入六位支付密码后自动提交并清除凭证', async () => {
    const wrapper = await mountView();

    await wrapper.get('.withdraw-page__form').trigger('submit');
    await nextTick();

    const dialog = wrapper.findComponent(Dialog);
    const passwordInput = wrapper.findComponent(PasswordInput);
    const keyboard = wrapper.findComponent(NumberKeyboard);

    expect(dialog.props('show')).toBe(true);
    expect(dialog.props('showConfirmButton')).toBe(false);
    expect(passwordInput.exists()).toBe(true);
    expect(keyboard.props('show')).toBe(true);

    keyboard.vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(dialog.props('show')).toBe(false);
    expect(passwordInput.props('value')).toBe('');
    expect(keyboard.props('show')).toBe(false);
    expect(financeApi.submitWithdrawal).toHaveBeenCalledWith({
      amount: '1000',
      paymentPassword: '123456',
    });
    expect(wrapper.vm.$router.currentRoute.value.name).toBe('withdraw-records');
  });

  it('提现提交无响应时进入记录页，不重新加载提交选项', async () => {
    const wrapper = await mountView();
    const replace = vi
      .spyOn(wrapper.vm.$router, 'replace')
      .mockResolvedValue(undefined);
    financeApi.submitWithdrawal.mockRejectedValueOnce(
      new AxiosError('Network Error', 'ERR_NETWORK'),
    );

    await wrapper.get('.withdraw-page__form').trigger('submit');
    wrapper
      .findComponent(NumberKeyboard)
      .vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(replace).toHaveBeenCalledWith({
      name: 'withdraw-records',
    });
    expect(financeApi.getWithdrawalConfig).toHaveBeenCalledTimes(1);
  });

  async function mountView(balance = '1000.00') {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    useAuthStore().setAccessToken('customer-token');
    financeApi.getCustomerUserInfo.mockReset().mockResolvedValue({
      balance,
      dialCode: '234',
      nickname: 'Amina',
      paymentPasswordSet: true,
      phone: '8012345678',
    });
    financeApi.getWithdrawalAccount.mockReset().mockResolvedValue({
      accountHolder: 'Amina Bello',
      accountNumber: '5514790707925347',
      available: true,
      bankName: 'Sterling Bank',
      id: '91',
      paymentBankId: '58',
    });
    financeApi.getWithdrawalConfig.mockReset().mockResolvedValue({
      amounts: ['1000', '3000'],
      feeRate: '25.00',
      maxAmount: '1000000',
      minAmount: '1000',
      submissionAllowed: true,
      submissionEnd: '12:00',
      submissionStart: '09:00',
      submissionWeekdays: [
        'MONDAY',
        'TUESDAY',
        'WEDNESDAY',
        'THURSDAY',
        'FRIDAY',
      ],
      submissionWindowEnabled: true,
    });
    financeApi.submitWithdrawal.mockReset().mockResolvedValue({
      accountHolder: 'Amina Bello',
      accountNumber: '5514790707925347',
      amount: '1000',
      bankName: 'Sterling Bank',
      createTime: '2026-08-14T08:00:00Z',
      fee: '250',
      id: '501',
      netAmount: '750',
      paymentBankId: '58',
      status: 'PENDING',
    });
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: WithdrawView, name: 'withdraw', path: '/fund/withdraw' },
        {
          component: { template: '<div />' },
          name: 'withdraw-records',
          path: '/fund/withdraw/records',
        },
        {
          component: { template: '<div />' },
          name: 'my-security-payment-password',
          path: '/my/security/payment-password',
        },
        {
          component: { template: '<div />' },
          name: 'bank-account',
          path: '/my/bank-account',
        },
      ],
    });
    await router.push('/fund/withdraw');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    const wrapper = mount(WithdrawView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { teleport: true },
      },
    });
    await flushPromises();
    return wrapper;
  }
});
