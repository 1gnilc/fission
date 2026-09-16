import { enableAutoUnmount, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { ActionSheet } from 'vant';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { usePreferences } from '#/stores';
import LoginView from '#/views/my/login/index.vue';

import { setupTestI18n } from './support/setup-i18n';

vi.mock('#/router', () => ({
  router: { currentRoute: { value: { fullPath: '/' } } },
}));

enableAutoUnmount(afterEach);

describe('login view', () => {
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
    const i18n = await setupTestI18n();
    const wrapper = mount(LoginView, {
      global: { plugins: [pinia, router, i18n], stubs: { NavBar: true } },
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
