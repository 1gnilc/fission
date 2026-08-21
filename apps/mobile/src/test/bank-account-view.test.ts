import type { RouterHistory } from 'vue-router';

import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import {
  createMemoryHistory,
  createRouter,
  createWebHistory,
} from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Dialog, List, NumberKeyboard, PasswordInput } from 'vant';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import BankAccountBind from '#/views/fund/bank-account/bind.vue';
import BankAccountView from '#/views/fund/bank-account/index.vue';
import {
  bankAccountDraft,
  replaceBankOptions,
  replaceSavedBankAccount,
  resetBankAccountDraft,
} from '#/views/fund/bank-account/model';
import BankAccountOptions from '#/views/fund/bank-account/options.vue';

const financeApi = vi.hoisted(() => ({
  bindWithdrawalAccount: vi.fn(),
  getWithdrawalAccount: vi.fn(),
  getPaymentBanks: vi.fn(),
}));
const vantApi = vi.hoisted(() => ({ showToast: vi.fn() }));

vi.mock('#/api/core', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core')>()),
  ...financeApi,
}));

vi.mock('vant/es', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vant/es')>()),
  ...vantApi,
}));

const account = {
  accountHolder: 'Amina Bello',
  accountNumber: '5514790707925347',
  available: true,
  bankCode: '057',
  bankName: 'Sterling Bank',
  id: '91',
  paymentBankId: '58',
};
const banks = Array.from({ length: 58 }, (_, index) => ({
  bankCode: index === 57 ? '057' : `${index + 30}`,
  channelTags: [],
  enabled: true,
  id: `${index + 1}`,
  name: index === 57 ? 'Zenith Bank' : `Bank ${index + 1}`,
}));

describe('bank account views', () => {
  it('keeps the change action but directs the Customer to their manager', async () => {
    const { router, wrapper } = await mountView(
      BankAccountView,
      '/my/bank-account',
    );

    expect(wrapper.findAll('.bank-account-view__account')).toHaveLength(1);
    expect(wrapper.text()).toContain('Sterling Bank');
    expect(wrapper.text()).toContain('5514790707925347');
    expect(wrapper.find('.bank-account-view__add').exists()).toBe(false);

    await wrapper.get('.bank-account-view__account').trigger('click');
    await flushPromises();

    expect(vantApi.showToast).toHaveBeenCalledWith({
      message: '如需修改提现账户，请联系客户经理。',
    });
    expect(router.currentRoute.value.name).toBe('bank-account');
  });

  it('keeps payment verification out of the saved account fields', async () => {
    const { wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
    );

    expect(wrapper.findAll('.bank-account-bind__setting')).toHaveLength(3);
    expect(wrapper.text()).toContain('账户持有人');
    expect(wrapper.text()).toContain('银行账号');
    expect(wrapper.text()).toContain('所属银行');
    expect(wrapper.find('input[name="paymentPassword"]').exists()).toBe(false);
    expect(bankAccountDraft).not.toHaveProperty('paymentPassword');
    expect(
      wrapper.get('.bank-account-bind__submit').attributes(),
    ).toHaveProperty('disabled');
  });

  it('saves automatically after entering the six-digit payment password', async () => {
    const { router, wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
    );

    await wrapper.get('input[name="accountHolder"]').setValue('Amina Bello');
    await wrapper.get('input[name="accountNumber"]').setValue('0123456789');
    bankAccountDraft.paymentBankId = '58';
    await nextTick();

    expect(
      wrapper.get('.bank-account-bind__submit').attributes('disabled'),
    ).toBeUndefined();

    await wrapper.get('.bank-account-bind__form').trigger('submit');
    await nextTick();

    const dialog = wrapper.findComponent(Dialog);
    const passwordInput = wrapper.findComponent(PasswordInput);
    const keyboard = wrapper.findComponent(NumberKeyboard);

    expect(dialog.props('show')).toBe(true);
    expect(dialog.props('showConfirmButton')).toBe(false);
    expect(passwordInput.exists()).toBe(true);
    expect(keyboard.props('show')).toBe(true);
    expect(router.currentRoute.value.name).toBe('bank-account-bind');

    keyboard.vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(dialog.props('show')).toBe(false);
    expect(passwordInput.props('value')).toBe('');
    expect(keyboard.props('show')).toBe(false);
    expect(financeApi.bindWithdrawalAccount).toHaveBeenCalledWith({
      accountHolder: 'Amina Bello',
      accountNumber: '0123456789',
      paymentPassword: '123456',
      paymentBankId: '58',
    });
    expect(router.currentRoute.value.name).toBe('bank-account');
  });

  it('returns to the account page without retaining the binding form in history', async () => {
    window.history.replaceState({}, '', '/');
    const history = createWebHistory();
    const { router, wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
      ['/my', '/my/bank-account'],
      history,
    );

    await wrapper.get('input[name="accountHolder"]').setValue('Amina Bello');
    await wrapper.get('input[name="accountNumber"]').setValue('0123456789');
    bankAccountDraft.paymentBankId = '58';
    await nextTick();

    await wrapper.get('.bank-account-bind__form').trigger('submit');
    wrapper
      .findComponent(NumberKeyboard)
      .vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(router.currentRoute.value.name).toBe('bank-account');

    router.back();
    await flushPromises();

    expect(router.currentRoute.value.path).toBe('/my');
    history.destroy();
    window.history.replaceState({}, '', '/');
  });

  it('directs an unset Customer to the Customer payment-password page', async () => {
    const { router, wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
    );
    const push = vi.spyOn(router, 'push').mockResolvedValue(undefined);
    useAuthStore().userInfo = {
      dialCode: '234',
      nickname: 'Amina',
      paymentPasswordSet: false,
      phone: '8012345678',
    };
    await wrapper.get('input[name="accountHolder"]').setValue('Amina Bello');
    await wrapper.get('input[name="accountNumber"]').setValue('0123456789');
    bankAccountDraft.paymentBankId = '58';
    await nextTick();

    await wrapper.get('.bank-account-bind__form').trigger('submit');
    await flushPromises();

    expect(push).toHaveBeenCalledWith({ name: 'my-security-payment-password' });
    expect(financeApi.bindWithdrawalAccount).not.toHaveBeenCalled();
  });

  it('refreshes Customer identity and redirects when the backend reports an unset password', async () => {
    const { router, wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
    );
    const auth = useAuthStore();
    const currentCustomer = {
      dialCode: '234',
      nickname: 'Amina',
      paymentPasswordSet: true,
      phone: '8012345678',
    };
    const refreshedCustomer = {
      ...currentCustomer,
      paymentPasswordSet: false,
    };
    auth.userInfo = currentCustomer;
    vi.spyOn(auth, 'getUserInfo').mockImplementation(async () => {
      auth.userInfo = refreshedCustomer;
      return refreshedCustomer;
    });
    financeApi.bindWithdrawalAccount.mockRejectedValueOnce({
      isAxiosError: true,
      response: { status: 400 },
    });
    await wrapper.get('input[name="accountHolder"]').setValue('Amina Bello');
    await wrapper.get('input[name="accountNumber"]').setValue('0123456789');
    bankAccountDraft.paymentBankId = '58';
    await nextTick();

    await wrapper.get('.bank-account-bind__form').trigger('submit');
    wrapper
      .findComponent(NumberKeyboard)
      .vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(auth.getUserInfo).toHaveBeenCalled();
    expect(router.currentRoute.value.name).toBe('my-security-payment-password');
  });

  it('loads the bank catalog in batches and filters the complete data set', async () => {
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
      ['/my/bank-account/bind'],
    );

    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      30,
    );

    wrapper.findComponent(List).vm.$emit('load');
    await nextTick();

    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      58,
    );

    await wrapper.get('input[type="search"]').setValue('Zenith');
    await nextTick();

    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      1,
    );

    await wrapper.get('.bank-account-options__bank--list').trigger('click');

    expect(bankAccountDraft.paymentBankId).toBe('58');
  });

  async function mountView(
    component: typeof BankAccountBind,
    path: string,
    previousPaths: string[] = [],
    history: RouterHistory = createMemoryHistory(),
  ) {
    resetBankAccountDraft();
    replaceBankOptions([]);
    replaceSavedBankAccount(null);
    financeApi.bindWithdrawalAccount.mockReset().mockResolvedValue(null);
    financeApi.getWithdrawalAccount.mockReset().mockResolvedValue(account);
    financeApi.getPaymentBanks.mockReset().mockResolvedValue(banks);
    vantApi.showToast.mockReset();
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history,
      routes: [
        {
          component: { template: '<div />' },
          name: 'my',
          path: '/my',
        },
        {
          component: BankAccountView,
          name: 'bank-account',
          path: '/my/bank-account',
        },
        {
          component: BankAccountBind,
          name: 'bank-account-bind',
          path: '/my/bank-account/bind',
        },
        {
          component: BankAccountOptions,
          name: 'bank-account-options',
          path: '/my/bank-account/options',
        },
        {
          component: { template: '<div />' },
          name: 'my-security-payment-password',
          path: '/my/security/payment-password',
        },
      ],
    });
    for (const previousPath of previousPaths) {
      await router.push(previousPath);
    }
    await router.push(path);
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(component, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { teleport: true },
      },
    });
    await flushPromises();

    return { router, wrapper };
  }
});
