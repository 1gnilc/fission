import { mount } from '@vue/test-utils';
import { createApp } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { describe, expect, it } from 'vitest';

import { setupI18n } from '#/locales';
import { usePreferences } from '#/stores';
import PrivacyPolicyView from '#/views/my/privacy-policy/index.vue';

describe('privacy policy view', () => {
  it('renders the localized policy sections', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: PrivacyPolicyView, path: '/my/privacy-policy' }],
    });
    await router.push('/my/privacy-policy');
    await router.isReady();
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(PrivacyPolicyView, {
      global: { plugins: [pinia, router, i18n] },
    });

    expect(wrapper.get('.privacy-policy-page__title').text()).toBe('隐私政策');
    expect(wrapper.findAll('.privacy-policy-page__section')).toHaveLength(5);
    expect(wrapper.text()).toContain('我们如何保护信息');
  });
});
