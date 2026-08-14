import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { ActionSheet } from 'vant';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import RegisterView from '#/views/my/register/index.vue';

describe('register view', () => {
  it('renders the complete static registration form', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: RegisterView, path: '/register' },
        { component: { template: '<main>Login</main>' }, path: '/login' },
        {
          component: { template: '<main>Privacy</main>' },
          name: 'privacy-policy',
          path: '/my/privacy-policy',
        },
      ],
    });
    await router.push({ path: '/register', query: { inviteCode: '012345' } });
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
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
          component: { template: '<main>Privacy</main>' },
          name: 'privacy-policy',
          path: '/my/privacy-policy',
        },
      ],
    });
    await router.push('/register');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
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
