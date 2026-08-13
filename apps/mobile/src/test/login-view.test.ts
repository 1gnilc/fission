import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { ActionSheet } from 'vant';
import { describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import LoginView from '#/views/my/login/index.vue';

vi.mock('#/router', () => ({
  router: { currentRoute: { value: { fullPath: '/' } } },
}));

describe('login view', () => {
  it('renders the reference-aligned static form', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: LoginView, path: '/login' },
        { component: { template: '<main>Register</main>' }, path: '/register' },
      ],
    });
    await router.push('/login');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(LoginView, {
      global: {
        plugins: [pinia, router, i18n],
      },
    });

    const inputs = wrapper.findAll('input');
    expect(inputs).toHaveLength(2);
    expect(wrapper.text()).toContain('手机号');
    expect(wrapper.text()).toContain('登录');
  });

  it('echoes the selected dial code', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: LoginView, path: '/login' }],
    });
    await router.push('/login');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(LoginView, {
      global: { plugins: [pinia, router, i18n] },
    });

    const sheets = wrapper.findAllComponents(ActionSheet);
    const sheet = sheets[sheets.length - 1];
    expect(sheet).toBeDefined();
    if (!sheet) {
      throw new Error('Dial code action sheet is not mounted');
    }
    sheet.vm.$emit('select', {
      name: '+1',
      value: '+1',
    });
    await wrapper.vm.$nextTick();

    expect(wrapper.find('.login-page__dial-code').text()).toContain('+1');
  });
});
