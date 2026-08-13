import { flushPromises, mount } from '@vue/test-utils';
import { createApp, defineComponent, h, nextTick, onUnmounted } from 'vue';
import { createMemoryHistory, createRouter } from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { ActionSheet } from 'vant';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthLayout } from '#/components/auth';
import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences } from '#/stores';

vi.mock('#/router', () => ({
  router: {
    currentRoute: { value: { fullPath: '/' } },
    replace: vi.fn(),
  },
}));

describe('auth layout', () => {
  beforeEach(() => {
    document.body.innerHTML = '<div id="test-root"></div>';
  });

  it('renders public pages without a customer session', async () => {
    const { publicPageMounted, wrapper } = await mountLayout('/');

    expect(publicPageMounted).toHaveBeenCalledOnce();
    expect(wrapper.find('.public-page').exists()).toBe(true);
    expect(wrapper.findComponent(ActionSheet).props('show')).toBe(false);
  });

  it('does not mount protected pages without a customer session', async () => {
    const { protectedPageMounted, wrapper } = await mountLayout('/my');

    expect(protectedPageMounted).not.toHaveBeenCalled();
    expect(wrapper.find('.protected-page').exists()).toBe(false);
    expect(wrapper.findComponent(ActionSheet).props('show')).toBe(true);
  });

  it('renders protected pages with a customer session', async () => {
    const { protectedPageMounted, wrapper } = await mountLayout('/my', true);

    expect(protectedPageMounted).toHaveBeenCalledOnce();
    expect(wrapper.find('.protected-page').exists()).toBe(true);
    expect(wrapper.findComponent(ActionSheet).props('show')).toBe(false);
  });

  it('unmounts a protected page when the customer session expires', async () => {
    const { auth, protectedPageUnmounted, wrapper } = await mountLayout(
      '/my',
      true,
    );

    auth.$reset();
    await nextTick();

    expect(protectedPageUnmounted).toHaveBeenCalledOnce();
    expect(wrapper.find('.protected-page').exists()).toBe(false);
    expect(wrapper.findComponent(ActionSheet).props('show')).toBe(true);
  });

  it('opens login with the current full path as redirect', async () => {
    const { router, wrapper } = await mountLayout('/my?tab=profile');

    wrapper.findComponent(ActionSheet).vm.$emit('select', {
      name: 'Go',
      value: 'login',
    });
    await flushPromises();

    expect(router.currentRoute.value.path).toBe('/login');
    expect(router.currentRoute.value.query.redirect).toBe(
      '%2Fmy%3Ftab%3Dprofile',
    );
  });

  it('returns to the public home page when login is cancelled', async () => {
    const { router, wrapper } = await mountLayout('/my');

    wrapper.findComponent(ActionSheet).vm.$emit('cancel');
    await flushPromises();

    expect(router.currentRoute.value.path).toBe('/');
    expect(wrapper.find('.public-page').exists()).toBe(true);
  });

  async function mountLayout(path: string, authenticated = false) {
    const publicPageMounted = vi.fn();
    const protectedPageMounted = vi.fn();
    const protectedPageUnmounted = vi.fn();
    const publicPage = defineComponent({
      name: 'PublicPage',
      setup() {
        publicPageMounted();
        return () => h('main', { class: 'public-page' }, 'Public');
      },
    });
    const protectedPage = defineComponent({
      name: 'ProtectedPage',
      setup() {
        protectedPageMounted();
        onUnmounted(protectedPageUnmounted);
        return () => h('main', { class: 'protected-page' }, 'Protected');
      },
    });
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { component: publicPage, path: '/' },
        { component: publicPage, path: '/login' },
        {
          component: protectedPage,
          meta: { requiresAuth: true },
          path: '/my',
        },
      ],
    });
    await router.push(path);
    await router.isReady();

    const pinia = createPinia();
    setActivePinia(pinia);
    const auth = useAuthStore();
    if (authenticated) {
      auth.setAccessToken('access');
    }
    usePreferences().setLocale('zh-CN');
    const i18n = await setupI18n(createApp({}));
    const wrapper = mount(AuthLayout, {
      attachTo: '#test-root',
      global: { plugins: [pinia, router, i18n] },
    });
    await flushPromises();

    return {
      auth,
      protectedPageMounted,
      protectedPageUnmounted,
      publicPageMounted,
      router,
      wrapper,
    };
  }
});
