import { enableAutoUnmount, flushPromises, mount } from '@vue/test-utils';
import { createApp, nextTick } from 'vue';
import {
  createMemoryHistory,
  createRouter,
  createWebHashHistory,
  RouterView,
} from 'vue-router';

import { createPinia, setActivePinia } from 'pinia';
import { Dialog, Field, Radio, RadioGroup, Uploader } from 'vant';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { setupI18n } from '#/locales';
import { useAuthStore, usePreferences, useThemeStore } from '#/stores';
import SettingView from '#/views/my/setting/index.vue';

const dialogMocks = vi.hoisted(() => ({
  showConfirmDialog: vi.fn(),
}));

vi.mock('vant/es', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vant/es')>()),
  showConfirmDialog: dialogMocks.showConfirmDialog,
}));

enableAutoUnmount(afterEach);

describe('setting view', () => {
  afterEach(() => vi.clearAllMocks());

  it('keeps the reference settings and adds theme selection', async () => {
    const wrapper = await mountView();

    expect(wrapper.findAll('.setting-page__item')).toHaveLength(6);
    expect(wrapper.text()).toContain('头像');
    expect(wrapper.text()).toContain('昵称');
    expect(wrapper.text()).not.toContain('姓名');
    expect(wrapper.text()).toContain('邮箱账号');
    expect(wrapper.text()).not.toContain('性别');
    expect(wrapper.text()).toContain('主题');
    expect(wrapper.get('[data-setting="theme"]').text()).toContain('深色');
    expect(wrapper.text()).toContain('清除缓存');
  });

  it('offers all themes and updates the persisted theme store', async () => {
    const wrapper = await mountView();

    await wrapper.get('[data-setting="theme"]').trigger('click');
    await nextTick();

    const dialog = wrapper.findComponent(Dialog);
    expect(dialog.props('title')).toBe('主题');
    expect(dialog.props('showCancelButton')).toBe(false);
    expect(
      wrapper.findAllComponents(Radio).map((radio) => radio.props('name')),
    ).toEqual(['light', 'dark', 'system']);

    wrapper.findComponent(RadioGroup).vm.$emit('update:modelValue', 'dark');
    await nextTick();

    expect(useThemeStore().theme).toBe('dark');
    expect(wrapper.get('[data-setting="theme"]').text()).toContain('深色');
  });

  it('opens profile fields in a dialog and applies local changes', async () => {
    const wrapper = await mountView();

    await wrapper.get('[data-setting="nickname"]').trigger('click');
    await nextTick();

    const dialog = wrapper.findComponent(Dialog);
    const field = wrapper.findComponent(Field);
    expect(dialog.props('show')).toBe(true);
    expect(dialog.props('title')).toBe('修改昵称');

    await field.setValue('Nova');
    dialog.vm.$emit('confirm');
    await nextTick();

    expect(wrapper.get('[data-setting="nickname"]').text()).toContain('Nova');
  });

  it('uses a single-image Vant uploader for the avatar dialog', async () => {
    const wrapper = await mountView();

    await wrapper.get('[data-setting="avatar"]').trigger('click');
    await nextTick();

    const uploader = wrapper.findComponent(Uploader);
    expect(uploader.exists()).toBe(true);
    expect(uploader.props('accept')).toBe('image/*');
    expect(uploader.props('maxCount')).toBe(1);
    expect(uploader.props('resultType')).toBe('dataUrl');
  });

  it('enables Profile Save only after a submitted field changes', async () => {
    const wrapper = await mountView();
    const save = wrapper.get('.setting-page__save');

    expect(save.attributes('disabled')).toBeDefined();

    await wrapper.get('[data-setting="nickname"]').trigger('click');
    await nextTick();
    await wrapper.findComponent(Field).setValue('Nova');
    wrapper.findComponent(Dialog).vm.$emit('confirm');
    await nextTick();

    expect(save.attributes('disabled')).toBeUndefined();
  });

  it('keeps repeated canceled back navigation on the setting route', async () => {
    dialogMocks.showConfirmDialog.mockRejectedValue('cancel');
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    useAuthStore().userInfo = {
      dialCode: '234',
      nickname: 'Customer',
      phone: '80666888',
    };
    const router = createRouter({
      history: createWebHashHistory(),
      routes: [
        { component: { template: '<main>My</main>' }, path: '/my' },
        { component: SettingView, path: '/my/setting' },
      ],
    });
    await router.replace('/my');
    await router.push('/my/setting');
    await router.isReady();
    const i18n = await setupI18n(createApp(SettingView));
    const wrapper = mount(
      { components: { RouterView }, template: '<RouterView />' },
      {
        global: { plugins: [pinia, router, i18n], stubs: { NavBar: true } },
      },
    );

    await wrapper.get('[data-setting="nickname"]').trigger('click');
    await nextTick();
    await wrapper.findComponent(Field).setValue('Nova');
    wrapper.findComponent(Dialog).vm.$emit('confirm');
    await nextTick();

    for (let attempt = 0; attempt < 2; attempt += 1) {
      router.back();
      await flushPromises();
      await vi.waitFor(() => {
        expect(dialogMocks.showConfirmDialog).toHaveBeenCalledTimes(
          attempt + 1,
        );
        expect(router.currentRoute.value.fullPath).toBe('/my/setting');
        expect(window.location.hash).toBe('#/my/setting');
      });
    }

    expect(dialogMocks.showConfirmDialog).toHaveBeenLastCalledWith(
      expect.objectContaining({ closeOnPopstate: false }),
    );
    wrapper.unmount();
    router.options.history.destroy();
  });

  async function mountView() {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    useAuthStore().userInfo = {
      dialCode: '234',
      nickname: 'Customer',
      phone: '80666888',
    };
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ component: SettingView, path: '/my/setting' }],
    });
    await router.push('/my/setting');
    await router.isReady();
    const i18n = await setupI18n(createApp(SettingView));
    return mount(SettingView, {
      global: {
        plugins: [pinia, router, i18n],
        stubs: { NavBar: true },
      },
    });
  }
});
