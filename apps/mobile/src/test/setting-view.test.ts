import type { Customer } from '#/api/core';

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
const profileApi = vi.hoisted(() => ({
  getCustomerUserInfo: vi.fn(),
  updateCustomerProfile: vi.fn(),
  uploadImage: vi.fn(),
}));

vi.mock('#/api/core/customer', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/core/customer')>()),
  getCustomerUserInfo: profileApi.getCustomerUserInfo,
  updateCustomerProfile: profileApi.updateCustomerProfile,
}));
vi.mock('#/composables/use-image-upload', () => ({
  uploadImage: profileApi.uploadImage,
}));

vi.mock('vant/es', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vant/es')>()),
  showConfirmDialog: dialogMocks.showConfirmDialog,
}));

enableAutoUnmount(afterEach);

describe('setting view', () => {
  afterEach(() => vi.clearAllMocks());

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

  it('submits the retained, uploaded, and cleared avatar object key', async () => {
    const customer = {
      balance: '0.00',
      currency: 'NGN',
      depositTotal: '0.00',
      invitationCode: '123456',
      paymentPasswordSet: false,
      withdrawTotal: '0.00',
      avatarObjectKey: 'images/original.png',
      avatarUrl: 'https://images.example.test/images/original.png',
      dialCode: '234',
      nickname: 'Customer',
      phone: '80666888',
    };
    const wrapper = await mountView(customer);
    profileApi.updateCustomerProfile.mockResolvedValue(undefined);
    profileApi.getCustomerUserInfo.mockResolvedValue({
      ...customer,
      nickname: 'Nova',
    });

    await wrapper.get('[data-setting="nickname"]').trigger('click');
    await wrapper.findComponent(Field).setValue('Nova');
    wrapper.findComponent(Dialog).vm.$emit('confirm');
    await nextTick();
    await wrapper.get('.setting-page__save').trigger('click');
    await flushPromises();
    expect(profileApi.updateCustomerProfile).toHaveBeenLastCalledWith({
      avatarObjectKey: customer.avatarObjectKey,
      email: null,
      nickname: 'Nova',
    });

    const file = new File(['photo'], 'avatar.png', { type: 'image/png' });
    const uploaded = {
      objectKey: 'images/uploaded.png',
      url: 'https://images.example.test/images/uploaded.png',
    };
    profileApi.uploadImage.mockResolvedValue(uploaded);
    profileApi.getCustomerUserInfo.mockResolvedValue({
      ...customer,
      avatarObjectKey: uploaded.objectKey,
      avatarUrl: uploaded.url,
      nickname: 'Nova',
    });
    await wrapper.get('[data-setting="avatar"]').trigger('click');
    wrapper.findComponent(Uploader).vm.$emit('update:modelValue', [{ file }]);
    wrapper.findComponent(Dialog).vm.$emit('confirm');
    await flushPromises();
    expect(profileApi.uploadImage).toHaveBeenCalledWith(file);
    expect(wrapper.get('.setting-page__avatar-image').attributes('src')).toBe(
      uploaded.url,
    );
    await wrapper.get('.setting-page__save').trigger('click');
    await flushPromises();
    expect(profileApi.updateCustomerProfile).toHaveBeenLastCalledWith({
      avatarObjectKey: uploaded.objectKey,
      email: null,
      nickname: 'Nova',
    });

    profileApi.getCustomerUserInfo.mockResolvedValue({
      ...customer,
      avatarObjectKey: undefined,
      avatarUrl: undefined,
      nickname: 'Nova',
    });
    await wrapper.get('[data-setting="avatar"]').trigger('click');
    wrapper.findComponent(Uploader).vm.$emit('update:modelValue', []);
    wrapper.findComponent(Dialog).vm.$emit('confirm');
    await nextTick();
    await wrapper.get('.setting-page__save').trigger('click');
    await flushPromises();
    expect(profileApi.updateCustomerProfile).toHaveBeenLastCalledWith({
      avatarObjectKey: null,
      email: null,
      nickname: 'Nova',
    });
    expect(profileApi.uploadImage).toHaveBeenCalledOnce();
  });

  it('keeps repeated canceled back navigation on the setting route', async () => {
    dialogMocks.showConfirmDialog.mockRejectedValue('cancel');
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    useAuthStore().userInfo = {
      balance: '0.00',
      currency: 'NGN',
      depositTotal: '0.00',
      invitationCode: '123456',
      paymentPasswordSet: false,
      withdrawTotal: '0.00',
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

  async function mountView(customer?: Customer) {
    const pinia = createPinia();
    setActivePinia(pinia);
    usePreferences().setLocale('zh-CN');
    useAuthStore().userInfo = customer ?? {
      balance: '0.00',
      currency: 'NGN',
      depositTotal: '0.00',
      invitationCode: '123456',
      paymentPasswordSet: false,
      withdrawTotal: '0.00',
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
