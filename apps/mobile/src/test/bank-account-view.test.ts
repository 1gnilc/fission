import type { Component } from 'vue';
import type { RouterHistory } from 'vue-router';

import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import {
  createMemoryHistory,
  createRouter,
  createWebHistory,
} from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import {
  ActionSheet,
  Dialog,
  List,
  NumberKeyboard,
  PasswordInput,
  PullRefresh,
} from 'vant';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import BankSelector from '#/views/fund/bank-account/bank-selector.vue';
import BankAccountBind from '#/views/fund/bank-account/bind.vue';
import BankAccountView from '#/views/fund/bank-account/index.vue';
import {
  bankAccountDraft,
  bankOptions,
  replaceBankOptions,
  replaceSavedBankAccount,
  resetBankAccountDraft,
} from '#/views/fund/bank-account/model';

const financeApi = vi.hoisted(() => ({
  bindWithdrawalAccount: vi.fn(),
  getWithdrawalAccount: vi.fn(),
  getPaymentBankPage: vi.fn(),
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
  dialCode: '234',
  phone: '8098765432',
  available: true,
  bankName: 'Sterling Bank',
  id: '91',
  paymentBankId: '58',
};
const banks = Array.from({ length: 58 }, (_, index) => ({
  id: `${index + 1}`,
  name: index === 57 ? 'Zenith Bank' : `Bank ${index + 1}`,
}));

function paymentBankPage(
  list: typeof banks,
  currentPage: number,
  totalPage: number,
  totalCount = list.length,
) {
  return { currentPage, list, pageSize: 30, totalCount, totalPage };
}

enableAutoUnmount(afterEach);

describe('bank account views', () => {
  it('keeps the change action but directs the Customer to their manager', async () => {
    const { router, wrapper } = await mountView(
      BankAccountView,
      '/my/bank-account',
    );

    expect(wrapper.findAll('.bank-account-view__account')).toHaveLength(1);
    expect(wrapper.text()).toContain('Sterling Bank');
    expect(wrapper.text()).toContain('5514790707925347');
    expect(wrapper.text()).toContain('+234 8098765432');
    expect(wrapper.find('.bank-account-view__bank-code').exists()).toBe(false);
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

    expect(wrapper.findAll('.bank-account-bind__setting')).toHaveLength(4);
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
    await wrapper.get('.bank-account-bind__dial-code').trigger('click');
    const dialCodes = wrapper.findComponent(ActionSheet);
    expect(dialCodes.props('show')).toBe(true);
    expect(dialCodes.props('actions')).toEqual([
      { name: '+234', value: '234' },
    ]);
    await dialCodes.get('.van-action-sheet__item').trigger('click');
    expect(dialCodes.props('show')).toBe(false);
    await wrapper.get('input[name="phone"]').setValue('2348098765432');
    expect(
      wrapper.get('.bank-account-bind__submit').attributes('disabled'),
    ).toBeDefined();
    await wrapper.get('input[name="phone"]').setValue('08098765432');
    expect(wrapper.get('.bank-account-bind__phone-error').text()).toBe(
      '11 位尼日利亚手机号请去掉开头的 0，填写后面的 10 位数字。',
    );
    expect(wrapper.get('input[name="phone"]').element).toHaveProperty(
      'value',
      '08098765432',
    );
    expect(
      wrapper.get('.bank-account-bind__submit').attributes('disabled'),
    ).toBeDefined();
    await wrapper.get('input[name="phone"]').setValue('8098765432');
    await nextTick();
    expect(wrapper.find('.bank-account-bind__phone-error').exists()).toBe(
      false,
    );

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
      dialCode: '234',
      phone: '8098765432',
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
    bankAccountDraft.phone = '8098765432';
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
    bankAccountDraft.phone = '8098765432';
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
    bankAccountDraft.phone = '8098765432';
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

  it('selects a bank in the binding popup and preserves the draft when Back closes it', async () => {
    const { router, wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
      ['/my/bank-account'],
    );
    await wrapper.get('input[name="accountHolder"]').setValue('Amina Bello');
    await wrapper.get('.bank-account-bind__bank').trigger('click');
    await vi.waitFor(() =>
      expect(router.currentRoute.value.query.bank).toBe('select'),
    );
    await flushPromises();
    expect(wrapper.findComponent(BankSelector).exists()).toBe(true);
    const bank = wrapper.findAll('.bank-selector__bank--list').at(0);
    if (!bank) throw new Error('Expected a Payment Bank choice');
    await bank.trigger('click');
    await vi.waitFor(() =>
      expect(router.currentRoute.value.query.bank).toBeUndefined(),
    );
    expect(router.currentRoute.value.path).toBe('/my/bank-account/bind');
    expect(bankAccountDraft.paymentBankId).toBe('1');
    expect(bankAccountDraft.accountHolder).toBe('Amina Bello');
    await wrapper.get('.bank-account-bind__bank').trigger('click');
    await vi.waitFor(() =>
      expect(router.currentRoute.value.query.bank).toBe('select'),
    );
    router.back();
    await vi.waitFor(() =>
      expect(wrapper.findComponent(BankSelector).exists()).toBe(false),
    );
    expect(router.currentRoute.value.path).toBe('/my/bank-account/bind');
    expect(bankAccountDraft.accountHolder).toBe('Amina Bello');
  });

  it('keeps bank results in place while a new search is pending', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    vi.useFakeTimers();
    try {
      financeApi.getPaymentBankPage.mockReturnValueOnce(new Promise(() => {}));
      await wrapper.get('input[type="search"]').setValue('Access');
      expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(30);
      expect(
        wrapper
          .findAll('.bank-selector__bank--list')
          .every((row) => row.attributes('disabled') !== undefined),
      ).toBe(true);
      await vi.advanceTimersByTimeAsync(300);
      expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(30);
    } finally {
      vi.useRealTimers();
    }
  });

  it('retries a failed replacement before allowing another bank page', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    financeApi.getPaymentBankPage.mockRejectedValueOnce(
      new Error('search failed'),
    );
    vi.useFakeTimers();
    try {
      await wrapper.get('input[type="search"]').setValue('Access');
      await vi.advanceTimersByTimeAsync(300);
      await flushPromises();
      const calls = financeApi.getPaymentBankPage.mock.calls.length;
      wrapper.findComponent(List).vm.$emit('load');
      await flushPromises();
      expect(financeApi.getPaymentBankPage).toHaveBeenCalledTimes(calls);
      expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(30);
      financeApi.getPaymentBankPage.mockResolvedValueOnce(
        paymentBankPage([{ id: '1', name: 'Access Bank' }], 1, 1),
      );
      await wrapper.get('.van-button').trigger('click');
      await flushPromises();
      expect(financeApi.getPaymentBankPage).toHaveBeenLastCalledWith(
        1,
        30,
        'Access',
        expect.any(AbortSignal),
      );
      expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(1);
      expect(
        wrapper.get('.bank-selector__bank--list').attributes('disabled'),
      ).toBeUndefined();
      expect(wrapper.text()).toContain('Access Bank');
    } finally {
      vi.useRealTimers();
    }
  });

  it('loads and appends server Payment Bank pages', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind', [
      '/my/bank-account/bind',
    ]);

    expect(financeApi.getPaymentBankPage).toHaveBeenCalledWith(
      1,
      30,
      undefined,
      expect.any(AbortSignal),
    );
    expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(30);
    expect(wrapper.find('.bank-selector__bank-code').exists()).toBe(false);

    wrapper.findComponent(List).vm.$emit('load');
    await flushPromises();

    expect(financeApi.getPaymentBankPage).toHaveBeenLastCalledWith(
      2,
      30,
      undefined,
      expect.any(AbortSignal),
    );
    expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(58);
    expect(wrapper.findComponent(List).props('finished')).toBe(true);

    const lastBank = wrapper.findAll('.bank-selector__bank--list').at(57);
    if (!lastBank) throw new Error('Expected the last Payment Bank option');
    await lastBank.trigger('click');

    expect(bankAccountDraft.paymentBankId).toBe('58');
  });

  it('stops automatic loading when a later Payment Bank page fails', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    financeApi.getPaymentBankPage.mockRejectedValueOnce(
      new Error('page two failed'),
    );

    wrapper.findComponent(List).vm.$emit('load');
    await flushPromises();

    expect(wrapper.findComponent(List).props('error')).toBe(true);
    expect(wrapper.findComponent(List).props('loading')).toBe(false);
    expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(30);
  });

  it('clears a load-more error when a new Payment Bank search starts', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    financeApi.getPaymentBankPage
      .mockRejectedValueOnce(new Error('page two failed'))
      .mockResolvedValueOnce(
        paymentBankPage([{ id: '1', name: 'Access Bank' }], 1, 1),
      );
    wrapper.findComponent(List).vm.$emit('load');
    await flushPromises();
    expect(wrapper.findComponent(List).props('error')).toBe(true);
    vi.useFakeTimers();

    try {
      await wrapper.get('input[type="search"]').setValue('Access');
      await vi.advanceTimersByTimeAsync(300);
      await flushPromises();

      expect(wrapper.findComponent(List).props('error')).toBe(false);
      expect(wrapper.text()).toContain('Access Bank');
    } finally {
      vi.useRealTimers();
    }
  });

  it('debounces Bank Name searches and aborts the replaced request', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    financeApi.getPaymentBankPage
      .mockReturnValueOnce(
        new Promise<ReturnType<typeof paymentBankPage>>(() => {}),
      )
      .mockResolvedValueOnce(
        paymentBankPage([{ id: '58', name: 'Zenith Bank' }], 1, 1),
      );
    wrapper.findComponent(List).vm.$emit('load');
    await nextTick();
    const replacedSignal = financeApi.getPaymentBankPage.mock.calls.at(
      -1,
    )?.[3] as AbortSignal | undefined;
    vi.useFakeTimers();

    try {
      await wrapper.get('input[type="search"]').setValue('Access');
      await vi.advanceTimersByTimeAsync(200);
      await wrapper.get('input[type="search"]').setValue('Zenith');
      await vi.advanceTimersByTimeAsync(299);

      expect(replacedSignal?.aborted).toBe(true);
      expect(
        financeApi.getPaymentBankPage.mock.calls.filter(
          (call) => call[2] !== undefined,
        ),
      ).toHaveLength(0);

      await vi.advanceTimersByTimeAsync(1);
      await flushPromises();

      expect(
        financeApi.getPaymentBankPage.mock.calls.filter(
          (call) => call[2] !== undefined,
        ),
      ).toHaveLength(1);
      expect(financeApi.getPaymentBankPage).toHaveBeenLastCalledWith(
        1,
        30,
        'Zenith',
        expect.any(AbortSignal),
      );
      expect(wrapper.text()).toContain('Zenith Bank');
    } finally {
      vi.useRealTimers();
    }
  });

  it('aborts the active request and ignores its response after unmount', async () => {
    let resolvePageTwo:
      | ((value: ReturnType<typeof paymentBankPage>) => void)
      | undefined;
    const pageTwo = new Promise<ReturnType<typeof paymentBankPage>>(
      (resolve) => {
        resolvePageTwo = resolve;
      },
    );
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    financeApi.getPaymentBankPage.mockReturnValueOnce(pageTwo);
    wrapper.findComponent(List).vm.$emit('load');
    await nextTick();
    const signal = financeApi.getPaymentBankPage.mock.calls[1]?.[3] as
      | AbortSignal
      | undefined;

    wrapper.unmount();

    expect(signal?.aborted).toBe(true);
    resolvePageTwo?.(
      paymentBankPage([{ id: '31', name: 'Unmounted Bank' }], 2, 2, 31),
    );
    await flushPromises();
    expect(bankOptions).toHaveLength(30);
    expect(bankOptions.map(({ name }) => name)).not.toContain('Unmounted Bank');
  });

  it('cancels a pending Bank Name search when unmounted', async () => {
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    vi.useFakeTimers();

    try {
      await wrapper.get('input[type="search"]').setValue('Access');
      wrapper.unmount();
      await vi.advanceTimersByTimeAsync(300);

      expect(
        financeApi.getPaymentBankPage.mock.calls.filter(
          (call) => call[2] === 'Access',
        ),
      ).toHaveLength(0);
    } finally {
      vi.useRealTimers();
    }
  });

  it('refreshes from page one and ignores an older page response', async () => {
    let resolvePageTwo:
      | ((value: ReturnType<typeof paymentBankPage>) => void)
      | undefined;
    const pageTwo = new Promise<ReturnType<typeof paymentBankPage>>(
      (resolve) => {
        resolvePageTwo = resolve;
      },
    );
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    bankAccountDraft.paymentBankId = '8';
    financeApi.getPaymentBankPage
      .mockReturnValueOnce(pageTwo)
      .mockResolvedValueOnce(
        paymentBankPage([{ id: '90', name: 'Refreshed Bank' }], 1, 1),
      );

    wrapper.findComponent(List).vm.$emit('load');
    await nextTick();
    const replacedSignal = financeApi.getPaymentBankPage.mock.calls.at(
      -1,
    )?.[3] as AbortSignal | undefined;
    wrapper.findComponent(PullRefresh).vm.$emit('refresh');
    await flushPromises();

    expect(replacedSignal?.aborted).toBe(true);
    expect(financeApi.getPaymentBankPage).toHaveBeenLastCalledWith(
      1,
      30,
      undefined,
      expect.any(AbortSignal),
    );
    expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(1);
    expect(wrapper.text()).toContain('Refreshed Bank');
    expect(wrapper.findComponent(List).props('finished')).toBe(true);
    expect(bankAccountDraft.paymentBankId).toBe('8');

    resolvePageTwo?.(
      paymentBankPage([{ id: '31', name: 'Stale Bank' }], 2, 2, 31),
    );
    await flushPromises();

    expect(wrapper.text()).not.toContain('Stale Bank');
    expect(wrapper.text()).toContain('Refreshed Bank');
  });

  it('searches Bank Names from page one and ignores stale search results', async () => {
    let resolveAccessSearch:
      | ((value: ReturnType<typeof paymentBankPage>) => void)
      | undefined;
    const accessSearch = new Promise<ReturnType<typeof paymentBankPage>>(
      (resolve) => {
        resolveAccessSearch = resolve;
      },
    );
    const { wrapper } = await mountView(BankSelector, '/my/bank-account/bind');
    bankAccountDraft.paymentBankId = '8';
    financeApi.getPaymentBankPage
      .mockReturnValueOnce(accessSearch)
      .mockResolvedValueOnce(
        paymentBankPage([{ id: '58', name: 'Zenith Bank' }], 1, 1),
      );
    vi.useFakeTimers();

    try {
      await wrapper.get('input[type="search"]').setValue('Access');
      await vi.advanceTimersByTimeAsync(300);
      await wrapper.get('input[type="search"]').setValue('Zenith');
      await vi.advanceTimersByTimeAsync(300);
      await flushPromises();

      expect(financeApi.getPaymentBankPage).toHaveBeenCalledWith(
        1,
        30,
        'Access',
        expect.any(AbortSignal),
      );
      expect(financeApi.getPaymentBankPage).toHaveBeenLastCalledWith(
        1,
        30,
        'Zenith',
        expect.any(AbortSignal),
      );
      expect(wrapper.findAll('.bank-selector__bank--list')).toHaveLength(1);
      expect(wrapper.text()).toContain('Zenith Bank');
      expect(bankAccountDraft.paymentBankId).toBe('8');

      resolveAccessSearch?.(
        paymentBankPage([{ id: '1', name: 'Access Bank' }], 1, 1),
      );
      await flushPromises();

      expect(wrapper.text()).not.toContain('Access Bank');
      expect(wrapper.text()).toContain('Zenith Bank');
    } finally {
      vi.useRealTimers();
    }
  });

  async function mountView(
    component: Component,
    path: string,
    previousPaths: string[] = [],
    history: RouterHistory = createMemoryHistory(),
  ) {
    resetBankAccountDraft();
    replaceBankOptions([]);
    replaceSavedBankAccount(null);
    financeApi.bindWithdrawalAccount.mockReset().mockResolvedValue(null);
    financeApi.getWithdrawalAccount.mockReset().mockResolvedValue(account);
    financeApi.getPaymentBankPage
      .mockReset()
      .mockImplementation((currentPage: number) =>
        Promise.resolve(
          paymentBankPage(
            currentPage === 1 ? banks.slice(0, 30) : banks.slice(30, 60),
            currentPage,
            2,
            banks.length,
          ),
        ),
      );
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
        stubs: { NavBar: true, teleport: true },
      },
    });
    await flushPromises();

    return { router, wrapper };
  }
});
