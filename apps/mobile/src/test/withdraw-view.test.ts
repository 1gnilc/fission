import { mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Dialog, NumberKeyboard, PasswordInput } from 'vant';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import WithdrawView from '#/views/fund/withdraw/index.vue';

describe('withdraw view', () => {
  it('keeps the reference page action and notice counts', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.withdraw-page__account')).toHaveLength(1);
    expect(wrapper.findAll('.withdraw-page__amount-option')).toHaveLength(10);
    expect(wrapper.findAll('.withdraw-page__submit')).toHaveLength(1);
    expect(wrapper.findAll('.withdraw-page__notice')).toHaveLength(5);
  });

  it('derives the fee and net amount from the available option', async () => {
    const wrapper = await mountView();
    const amountOptions = wrapper.findAll('.withdraw-page__amount-option');

    expect(amountOptions[0]?.attributes('aria-pressed')).toBe('true');
    expect(
      amountOptions.filter(
        (option) => option.attributes('disabled') !== undefined,
      ),
    ).toHaveLength(9);
    expect(wrapper.text()).toContain('₦1,000.00');
    expect(wrapper.text()).toContain('25%');
    expect(wrapper.text()).toContain('₦250.00');
    expect(wrapper.text()).toContain('₦750.00');
  });

  it('submits automatically after entering the six-digit payment password', async () => {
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
    await nextTick();

    expect(dialog.props('show')).toBe(false);
    expect(passwordInput.props('value')).toBe('');
    expect(keyboard.props('show')).toBe(false);
  });

  async function mountView() {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('en-US');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: WithdrawView, path: '/fund/withdraw' }],
    });
    await router.push('/fund/withdraw');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));

    return mount(WithdrawView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });
  }
});
