import { flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Dialog, NumberKeyboard, PasswordInput } from 'vant';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import BankAccountEdit from '#/views/fund/bank-account/edit.vue';
import BankAccountList from '#/views/fund/bank-account/index.vue';
import {
  bankAccountDraft,
  resetBankAccountDraft,
  savedBankAccounts,
} from '#/views/fund/bank-account/model';
import BankAccountOptions from '#/views/fund/bank-account/options.vue';

describe('bank account views', () => {
  it('renders the saved account and opens the add form', async () => {
    const { router, wrapper } = await mountView(
      BankAccountList,
      '/my/bank-account',
    );

    expect(wrapper.findAll('.bank-account-list__account')).toHaveLength(1);
    expect(wrapper.text()).toContain('Sterling Bank');
    expect(wrapper.text()).toContain('5514790707925347');
    expect(
      wrapper.get('.bank-account-list__add').attributes('aria-label'),
    ).toBe('添加银行账户');

    await wrapper.get('.bank-account-list__add').trigger('click');
    await flushPromises();

    expect(router.currentRoute.value.name).toBe('bank-account-edit');
    expect(bankAccountDraft.mode).toBe('create');
  });

  it('keeps payment verification out of the saved account fields', async () => {
    const { wrapper } = await mountView(
      BankAccountEdit,
      '/my/bank-account/edit',
    );

    expect(wrapper.findAll('.bank-account-edit__setting')).toHaveLength(3);
    expect(wrapper.text()).toContain('持卡人姓名');
    expect(wrapper.text()).toContain('银行账号');
    expect(wrapper.text()).toContain('所属银行');
    expect(wrapper.find('input[name="paymentPassword"]').exists()).toBe(false);
    expect(bankAccountDraft).not.toHaveProperty('paymentPassword');
    expect(
      wrapper.get('.bank-account-edit__submit').attributes(),
    ).toHaveProperty('disabled');
  });

  it('saves automatically after entering the six-digit payment password', async () => {
    const originalCount = savedBankAccounts.length;
    const { router, wrapper } = await mountView(
      BankAccountEdit,
      '/my/bank-account/edit',
    );

    await wrapper.get('input[name="holder"]').setValue('Amina Bello');
    await wrapper.get('input[name="accountNumber"]').setValue('0123456789');
    bankAccountDraft.bankCode = '057';
    await nextTick();

    expect(
      wrapper.get('.bank-account-edit__submit').attributes('disabled'),
    ).toBeUndefined();

    await wrapper.get('.bank-account-edit__form').trigger('submit');
    await nextTick();

    const dialog = wrapper.findComponent(Dialog);
    const passwordInput = wrapper.findComponent(PasswordInput);
    const keyboard = wrapper.findComponent(NumberKeyboard);

    expect(dialog.props('show')).toBe(true);
    expect(dialog.props('showConfirmButton')).toBe(false);
    expect(passwordInput.exists()).toBe(true);
    expect(keyboard.props('show')).toBe(true);
    expect(savedBankAccounts).toHaveLength(originalCount);
    expect(router.currentRoute.value.name).toBe('bank-account-edit');

    keyboard.vm.$emit('update:modelValue', '123456');
    await flushPromises();

    expect(dialog.props('show')).toBe(false);
    expect(passwordInput.props('value')).toBe('');
    expect(keyboard.props('show')).toBe(false);
    expect(savedBankAccounts).toHaveLength(originalCount + 1);
    expect(savedBankAccounts.at(-1)).toMatchObject({
      accountNumber: '0123456789',
      bankCode: '057',
      holder: 'Amina Bello',
    });
    expect(router.currentRoute.value.name).toBe('bank-account');

    savedBankAccounts.splice(originalCount);
  });

  it('shows only the complete bank list and filters it', async () => {
    const { wrapper } = await mountView(
      BankAccountOptions,
      '/my/bank-account/options',
      '/my/bank-account/edit',
    );

    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      28,
    );

    await wrapper.get('input[type="search"]').setValue('Zenith');
    await nextTick();

    expect(wrapper.findAll('.bank-account-options__bank--list')).toHaveLength(
      1,
    );

    await wrapper.get('.bank-account-options__bank--list').trigger('click');

    expect(bankAccountDraft.bankCode).toBe('057');
  });

  async function mountView(
    component: typeof BankAccountEdit,
    path: string,
    previousPath?: string,
  ) {
    resetBankAccountDraft();
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          component: BankAccountList,
          name: 'bank-account',
          path: '/my/bank-account',
        },
        {
          component: BankAccountEdit,
          name: 'bank-account-edit',
          path: '/my/bank-account/edit',
        },
        {
          component: BankAccountOptions,
          name: 'bank-account-options',
          path: '/my/bank-account/options',
        },
      ],
    });
    if (previousPath) await router.push(previousPath);
    await router.push(path);
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(component, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });

    return { router, wrapper };
  }
});
