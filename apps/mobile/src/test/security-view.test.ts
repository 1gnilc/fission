import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Button, NumberKeyboard, PasswordInput } from 'vant';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';
import SecurityView from '#/views/my/security/index.vue';

vi.mock('#/api/core', () => ({
  updateCustomerPassword: vi.fn().mockResolvedValue(undefined),
  updateCustomerPaymentPassword: vi.fn().mockResolvedValue(undefined),
  getCustomerUserInfo: vi.fn().mockResolvedValue({ paymentPasswordSet: true }),
}));

enableAutoUnmount(afterEach);

describe('security view', () => {
  it('shows login and payment password entries', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.security-page__entry')).toHaveLength(2);
    expect(wrapper.text()).toContain('登录密码');
    expect(wrapper.text()).toContain('支付密码');
    expect(
      wrapper.get('[data-security-section="login"]').attributes('href'),
    ).toBe('/my/security/login-password');
    expect(
      wrapper.get('[data-security-section="payment"]').attributes('href'),
    ).toBe('/my/security/payment-password');
  });

  it('changes a login password with old, new, and confirmation fields', async () => {
    const wrapper = await mountView('login');

    expect(wrapper.findAll('input[type="password"]')).toHaveLength(3);

    await wrapper
      .get('input[name="currentPassword"]')
      .setValue('OldPassword1!');
    await wrapper.get('input[name="newPassword"]').setValue('NewPassword1!');
    await wrapper
      .get('input[name="confirmPassword"]')
      .setValue('NewPassword1!');

    expect(wrapper.findComponent(Button).props('disabled')).toBe(false);

    await wrapper.get('form').trigger('submit');
    await nextTick();

    const currentPasswordInput = wrapper.get('input[name="currentPassword"]')
      .element as HTMLInputElement;
    const newPasswordInput = wrapper.get('input[name="newPassword"]')
      .element as HTMLInputElement;
    const confirmPasswordInput = wrapper.get('input[name="confirmPassword"]')
      .element as HTMLInputElement;

    expect(currentPasswordInput.value).toBe('');
    expect(newPasswordInput.value).toBe('');
    expect(confirmPasswordInput.value).toBe('');
  });

  it('accepts the backend Unicode Customer Password Rule', async () => {
    const wrapper = await mountView('login');

    await wrapper
      .get('input[name="currentPassword"]')
      .setValue('OldPassword1!');
    await wrapper.get('input[name="newPassword"]').setValue('Ää12345#');
    await wrapper.get('input[name="confirmPassword"]').setValue('Ää12345#');

    expect(wrapper.findComponent(Button).props('disabled')).toBe(false);
  });

  it('uses Vant password inputs and number keyboard for payment passwords', async () => {
    const wrapper = await mountView('payment');
    await flushPromises();
    const passwordInputs = wrapper.findAllComponents(PasswordInput);
    const keyboard = wrapper.findComponent(NumberKeyboard);

    expect(passwordInputs).toHaveLength(3);
    expect(keyboard.exists()).toBe(true);
    expect(keyboard.props('maxlength')).toBe(6);

    passwordInputs[0]?.vm.$emit('focus');
    await nextTick();
    expect(keyboard.props('show')).toBe(true);
    keyboard.vm.$emit('update:modelValue', '123456');
    await nextTick();

    passwordInputs[1]?.vm.$emit('focus');
    keyboard.vm.$emit('update:modelValue', '654321');
    await nextTick();

    passwordInputs[2]?.vm.$emit('focus');
    keyboard.vm.$emit('update:modelValue', '654321');
    await nextTick();

    expect(passwordInputs.map((input) => input.props('value'))).toEqual([
      '123456',
      '654321',
      '654321',
    ]);
    expect(wrapper.findComponent(Button).props('disabled')).toBe(false);

    await wrapper.get('form').trigger('submit');
    await nextTick();

    expect(passwordInputs.map((input) => input.props('value'))).toEqual([
      '',
      '',
      '',
    ]);
    expect(keyboard.props('show')).toBe(false);
  });

  async function mountView(mode?: 'login' | 'payment') {
    const pinia = createPinia();
    setActivePinia(pinia);
    if (mode === 'payment') {
      useAuthStore().setAccessToken('access');
    }
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          component: SecurityView,
          name: 'my-security',
          path: '/my/security',
        },
        {
          component: SecurityView,
          name: 'my-security-login-password',
          path: '/my/security/login-password',
        },
        {
          component: SecurityView,
          name: 'my-security-payment-password',
          path: '/my/security/payment-password',
        },
      ],
    });
    await router.push({
      name: mode ? `my-security-${mode}-password` : 'my-security',
    });
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    return mount(SecurityView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
  }
});
