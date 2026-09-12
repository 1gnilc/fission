import type { RouterHistory } from 'vue-router';

import { flushPromises, mount } from '@vue/test-utils';
import { createApp, defineComponent, h, nextTick } from 'vue';
import {
  createMemoryHistory,
  createRouter,
  createWebHistory,
  RouterView,
} from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import {
  Button,
  Dialog,
  List,
  NumberKeyboard,
  PasswordInput,
  PullRefresh,
} from 'vant';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import BankAccountBind from '#/views/fund/bank-account/bind.vue';
import { binding } from '#/views/fund/bank-account/binding';
import BankAccountView from '#/views/fund/bank-account/index.vue';
import { replaceSavedBankAccount } from '#/views/fund/bank-account/model';
import BankAccountOptions from '#/views/fund/bank-account/options.vue';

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

describe('bank account views', () => {
  it.each([
    { action: 'return', id: '58', name: 'Zenith Bank' },
    { action: 'search and return', id: '58', name: 'Zenith Bank' },
    { action: 'select another bank', id: '1', name: 'Bank 1' },
  ])(
    'keeps the displayed and submitted bank consistent after $action',
    async ({ action, id, name }) => {
      const { router, wrapper } = await mountView(
        BankAccountBind,
        '/my/bank-account/bind',
        [],
        createMemoryHistory(),
        true,
      );
      await wrapper
        .get('input[name="accountHolder"]')
        .setValue(' Amina   Bello ');
      await wrapper.get('input[name="accountNumber"]').setValue('ab 123');
      await wrapper.get('.bank-account-bind__bank').trigger('click');
      await flushPromises();
      wrapper.findComponent(List).vm.$emit('load');
      await flushPromises();
      await wrapper
        .get('.bank-account-options__bank:last-child')
        .trigger('click');
      await flushPromises();
      expect(wrapper.get('.bank-account-bind__bank').text()).toContain(
        'Zenith Bank',
      );

      await wrapper.get('.bank-account-bind__bank').trigger('click');
      await flushPromises();
      if (action === 'search and return') {
        financeApi.getPaymentBankPage.mockResolvedValueOnce(
          paymentBankPage([{ id: '1', name: 'Bank 1' }], 1, 1),
        );
        vi.useFakeTimers();
        try {
          await wrapper.get('input[type="search"]').setValue('Bank 1');
          await vi.advanceTimersByTimeAsync(300);
          await flushPromises();
        } finally {
          vi.useRealTimers();
        }
      }
      if (action === 'select another bank') {
        await wrapper
          .get('.bank-account-options__bank:first-child')
          .trigger('click');
      } else {
        router.back();
      }
      await flushPromises();
      expect(wrapper.get('.bank-account-bind__bank').text()).toContain(name);
      expect(wrapper.get('input[name="accountHolder"]').element).toHaveProperty(
        'value',
        ' Amina   Bello ',
      );
      await wrapper.get('.bank-account-bind__form').trigger('submit');
      wrapper
        .findComponent(NumberKeyboard)
        .vm.$emit('update:modelValue', '123456');
      await flushPromises();
      expect(financeApi.bindWithdrawalAccount).toHaveBeenCalledWith({
        accountHolder: 'Amina Bello',
        accountNumber: 'AB123',
        paymentBankId: id,
        paymentPassword: '123456',
      });
      expect(router.currentRoute.value.name).toBe('bank-account');
      expect(binding.formValues).toEqual({
        accountHolder: '',
        accountNumber: '',
        paymentBank: undefined,
      });
      wrapper.unmount();
    },
  );

  it('keeps the change action but directs the Customer to their manager', async () => {
    const { router, wrapper } = await mountView(
      BankAccountView,
      '/my/bank-account',
    );

    expect(wrapper.findAll('.bank-account-view__account')).toHaveLength(1);
    expect(wrapper.text()).toContain('Sterling Bank');
    expect(wrapper.text()).toContain('5514790707925347');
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

    expect(wrapper.findAll('.bank-account-bind__setting')).toHaveLength(3);
    expect(wrapper.text()).toContain('账户持有人');
    expect(wrapper.text()).toContain('银行账号');
    expect(wrapper.text()).toContain('所属银行');
    expect(wrapper.find('input[name="paymentPassword"]').exists()).toBe(false);
    expect(binding.formValues).not.toHaveProperty('paymentPassword');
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
    binding.formValues.paymentBank = { id: '58', name: 'Zenith Bank' };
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

  it('preserves the draft and clears the password when binding receives no response', async () => {
    const { router, wrapper } = await mountView(
      BankAccountBind,
      '/my/bank-account/bind',
    );
    await wrapper
      .get('input[name="accountHolder"]')
      .setValue(' Amina   Bello ');
    await wrapper.get('input[name="accountNumber"]').setValue('ab 123');
    binding.formValues.paymentBank = { id: '58', name: 'Zenith Bank' };
    financeApi.bindWithdrawalAccount.mockRejectedValueOnce({
      isAxiosError: true,
    });
    await nextTick();
    await wrapper.get('.bank-account-bind__form').trigger('submit');
    wrapper
      .findComponent(NumberKeyboard)
      .vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(binding.formValues).toEqual({
      accountHolder: ' Amina   Bello ',
      accountNumber: 'ab 123',
      paymentBank: { id: '58', name: 'Zenith Bank' },
    });
    expect(wrapper.findComponent(PasswordInput).props('value')).toBe('');
    expect(wrapper.findComponent(Dialog).props('show')).toBe(false);
    expect(wrapper.findComponent(Button).props('loading')).toBe(false);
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
    binding.formValues.paymentBank = { id: '58', name: 'Zenith Bank' };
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
      balance: '0.00',
      currency: 'NGN',
      depositTotal: '0.00',
      invitationCode: '123456',
      withdrawTotal: '0.00',
      dialCode: '234',
      nickname: 'Amina',
      paymentPasswordSet: false,
      phone: '8012345678',
    };
    await wrapper.get('input[name="accountHolder"]').setValue('Amina Bello');
    await wrapper.get('input[name="accountNumber"]').setValue('0123456789');
    binding.formValues.paymentBank = { id: '58', name: 'Zenith Bank' };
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
      balance: '0.00',
      currency: 'NGN',
      depositTotal: '0.00',
      invitationCode: '123456',
      withdrawTotal: '0.00',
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
    binding.formValues.paymentBank = { id: '58', name: 'Zenith Bank' };
    await nextTick();

    await wrapper.get('.bank-account-bind__form').trigger('submit');
    wrapper
      .findComponent(NumberKeyboard)
      .vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(auth.getUserInfo).toHaveBeenCalled();
    expect(router.currentRoute.value.name).toBe('my-security-payment-password');
  });

  it('loads and appends server Payment Bank pages', async () => {
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
      ['/my/bank-account/bind'],
    );

    expect(financeApi.getPaymentBankPage).toHaveBeenCalledWith(
      1,
      30,
      undefined,
      expect.any(AbortSignal),
    );
    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      30,
    );
    expect(wrapper.find('.bank-account-options__bank-code').exists()).toBe(
      false,
    );

    wrapper.findComponent(List).vm.$emit('load');
    await flushPromises();

    expect(financeApi.getPaymentBankPage).toHaveBeenLastCalledWith(
      2,
      30,
      undefined,
      expect.any(AbortSignal),
    );
    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      58,
    );
    expect(wrapper.findComponent(List).props('finished')).toBe(true);

    const lastBank = wrapper
      .findAll('.bank-account-options__bank--list')
      .at(57);
    if (!lastBank) throw new Error('Expected the last Payment Bank option');
    await lastBank.trigger('click');

    expect(binding.formValues.paymentBank?.id).toBe('58');
  });

  it('stops automatic loading when a later Payment Bank page fails', async () => {
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
    financeApi.getPaymentBankPage.mockRejectedValueOnce(
      new Error('page two failed'),
    );

    wrapper.findComponent(List).vm.$emit('load');
    await flushPromises();

    expect(wrapper.findComponent(List).props('error')).toBe(true);
    expect(wrapper.findComponent(List).props('loading')).toBe(false);
    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      30,
    );
  });

  it('clears a load-more error when a new Payment Bank search starts', async () => {
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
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
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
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

  it('aborts the active Payment Bank request on unmount', async () => {
    let resolvePageTwo:
      | ((value: ReturnType<typeof paymentBankPage>) => void)
      | undefined;
    const pageTwo = new Promise<ReturnType<typeof paymentBankPage>>(
      (resolve) => {
        resolvePageTwo = resolve;
      },
    );
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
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
  });

  it('cancels a pending Bank Name search when unmounted', async () => {
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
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
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
    binding.formValues.paymentBank = { id: '8', name: 'Bank 8' };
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
    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      1,
    );
    expect(wrapper.text()).toContain('Refreshed Bank');
    expect(wrapper.findComponent(List).props('finished')).toBe(true);
    expect(binding.formValues.paymentBank?.id).toBe('8');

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
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
    );
    binding.formValues.paymentBank = { id: '8', name: 'Bank 8' };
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
      expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
        1,
      );
      expect(wrapper.text()).toContain('Zenith Bank');
      expect(binding.formValues.paymentBank?.id).toBe('8');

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
    component: typeof BankAccountBind,
    path: string,
    previousPaths: string[] = [],
    history: RouterHistory = createMemoryHistory(),
    renderRoutes = false,
  ) {
    binding.start();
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
    const wrapper = mount(
      renderRoutes ? defineComponent(() => () => h(RouterView)) : component,
      {
        global: {
          plugins: [pinia, router, i18n],
          stubs: { teleport: true },
        },
      },
    );
    await flushPromises();

    return { router, wrapper };
  }
});
