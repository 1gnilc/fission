import { mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { ActionSheet } from 'vant';
import { describe, expect, it } from 'vitest';

import { usePreferences } from '#/stores';
import RegisterView from '#/views/my/register/index.vue';

import { RouteStub } from './support/route-stub';
import { setupTestI18n } from './support/setup-i18n';

describe('register view', () => {
  it('renders the complete static registration form', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: RegisterView, path: '/register' },
        { component: RouteStub, path: '/login' },
        {
          component: RouteStub,
          name: 'privacy-policy',
          path: '/my/privacy-policy',
        },
      ],
    });
    await router.push({ path: '/register', query: { inviteCode: '012345' } });
    await router.isReady();
    const i18n = await setupTestI18n();
    const wrapper = mount(RegisterView, {
      global: { plugins: [pinia, router, i18n] },
    });

    expect(wrapper.findAll('.van-field input')).toHaveLength(4);
    expect(
      (wrapper.find('input[name="inviteCode"]').element as HTMLInputElement)
        .value,
    ).toBe('012345');
    expect(wrapper.find('[role="checkbox"]').exists()).toBe(true);
    expect(wrapper.text()).not.toContain('3 6 8 4');
    expect(wrapper.text()).toContain('隐私政策');
  });

  it('echoes the selected dial code', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: RegisterView, path: '/register' },
        {
          component: RouteStub,
          name: 'privacy-policy',
          path: '/my/privacy-policy',
        },
      ],
    });
    await router.push('/register');
    await router.isReady();
    const i18n = await setupTestI18n();
    const wrapper = mount(RegisterView, {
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

    expect(wrapper.find('.register-page__dial-code').text()).toContain('+1');
  });
});
