/* eslint-disable vue/one-component-per-file -- Local stubs keep the workflow test focused on drawer behavior. */
import type { ImageUploadOptions } from '@vben/plugins/tiptap';

import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import AnnouncementForm from '../components/form.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

const runtime = vi.hoisted(() => ({
  api: {
    createAnnouncement: vi.fn(),
    getAnnouncementInfo: vi.fn(),
    updateAnnouncement: vi.fn(),
  },
  confirmClose: vi.fn(),
  drawerApi: {
    close: vi.fn(),
    getData: vi.fn(),
    lock: vi.fn(),
    setState: vi.fn(),
    unlock: vi.fn(),
  },
  drawerData: {} as Record<string, unknown>,
  drawerOptions: undefined as DrawerOptions | undefined,
  equal: true,
  messages: {
    error: vi.fn(),
    success: vi.fn(),
    warning: vi.fn(),
  },
  uploadImage: vi.fn(),
}));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Drawer = defineComponent({
    name: 'TestDrawer',
    setup(_, { slots }) {
      return () => h('div', slots.default?.());
    },
  });
  return {
    useVbenDrawer: (options: DrawerOptions) => {
      runtime.drawerOptions = options;
      return [Drawer, runtime.drawerApi];
    },
    VbenButton: defineComponent({
      emits: ['click'],
      setup(_, { emit, slots }) {
        return () =>
          h('button', { onClick: () => emit('click') }, slots.default?.());
      },
    }),
  };
});

vi.mock('@vben/plugins/tiptap', async () => {
  const { defineComponent } = await import('vue');
  return {
    VbenTiptap: defineComponent({
      name: 'VbenTiptap',
      props: {
        imageUpload: { default: undefined, type: Object },
        modelValue: { default: undefined, type: String },
      },
      emits: ['update:modelValue'],
      render: () => null,
    }),
  };
});

vi.mock('@vben/utils', () => ({ isEqual: () => runtime.equal }));

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const SlotContainer = defineComponent({
    setup(_, { slots }) {
      return () => h('div', slots.default?.());
    },
  });
  return {
    ElAlert: SlotContainer,
    ElInput: defineComponent({
      name: 'ElInput',
      props: { modelValue: { default: undefined, type: String } },
      emits: ['update:modelValue'],
      render: () => null,
    }),
    ElMessage: runtime.messages,
    ElRadio: SlotContainer,
    ElRadioGroup: defineComponent({
      name: 'ElRadioGroup',
      props: {
        disabled: Boolean,
        modelValue: { default: undefined, type: String },
      },
      emits: ['update:modelValue'],
      setup(_, { slots }) {
        return () => h('div', slots.default?.());
      },
    }),
    ElTabPane: SlotContainer,
    ElTabs: SlotContainer,
  };
});

vi.mock('#/api/content', () => ({
  ContentApi: {
    AnnouncementScopes: ['ALL_CUSTOMERS', 'SPECIFIC_CUSTOMERS'],
    AnnouncementRecipientLimit: 1000,
    Locales: ['en-US', 'ha-NG', 'yo-NG'],
  },
  createAnnouncement: runtime.api.createAnnouncement,
  getAnnouncementInfo: runtime.api.getAnnouncementInfo,
  updateAnnouncement: runtime.api.updateAnnouncement,
}));
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_MAX_SIZE: 3 * 1024 * 1024,
  IMAGE_TYPES: ['image/png'],
  uploadImage: runtime.uploadImage,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));
vi.mock('../components/recipient-selector.vue', async () => {
  const { defineComponent } = await import('vue');
  return {
    default: defineComponent({
      name: 'RecipientSelector',
      props: { modelValue: { default: () => [], type: Array } },
      emits: ['update:modelValue'],
      render: () => null,
    }),
  };
});

describe('announcement form workflow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.equal = true;
    runtime.drawerData = {
      row: {
        enabled: true,
        id: '9',
      },
    };
    runtime.drawerApi.getData.mockImplementation(() => runtime.drawerData);
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.api.createAnnouncement.mockResolvedValue(undefined);
    runtime.api.getAnnouncementInfo.mockResolvedValue({
      scope: 'SPECIFIC_CUSTOMERS',
      enabled: true,
      id: '9',
      recipients: [{ dialCode: '234', id: '21', phone: '8012345678' }],
      variants: [{ body: '<p>Body</p>', locale: 'en-US', title: 'Title' }],
    });
    runtime.api.updateAnnouncement.mockResolvedValue(undefined);
    runtime.confirmClose.mockResolvedValue(true);
  });

  it('blocks save after a Body upload failure until another upload succeeds', async () => {
    const wrapper = mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    const imageUpload = wrapper
      .findComponent({ name: 'VbenTiptap' })
      .props('imageUpload') as ImageUploadOptions;
    const image = new File(['image'], 'body.png', { type: 'image/png' });

    runtime.uploadImage.mockRejectedValueOnce(new Error('upload failed'));
    await expect(imageUpload.upload(image)).rejects.toThrow('upload failed');
    await options.onConfirm();

    expect(runtime.api.updateAnnouncement).not.toHaveBeenCalled();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.announcement.messages.bodyImageUploadFailed',
    );

    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/body.png',
      url: 'https://images.example.test/images/body.png',
    });
    await imageUpload.upload(image);
    await options.onConfirm();

    expect(runtime.api.updateAnnouncement).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.lock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('stops incomplete locale input before locking', async () => {
    runtime.drawerData = {};
    mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);

    await options.onConfirm();

    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.announcement.validation.variantIncomplete',
    );
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createAnnouncement).not.toHaveBeenCalled();
  });

  it('requires an explicit Scope when creating an Announcement', async () => {
    runtime.drawerData = {};
    const wrapper = mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    expect(
      wrapper.findComponent({ name: 'ElRadioGroup' }).props('modelValue'),
    ).toBeUndefined();
    wrapper
      .findAllComponents({ name: 'ElInput' })[0]
      ?.vm.$emit('update:modelValue', 'Title');
    wrapper
      .findAllComponents({ name: 'VbenTiptap' })[0]
      ?.vm.$emit('update:modelValue', '<p>Body</p>');
    await wrapper.vm.$nextTick();

    await options.onConfirm();

    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.announcement.validation.scopeRequired',
    );
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createAnnouncement).not.toHaveBeenCalled();
  });

  it('loads edit details, locks an enabled Scope, and keeps recipients editable', async () => {
    const wrapper = mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);

    expect(runtime.api.getAnnouncementInfo).toHaveBeenCalledWith('9');
    expect(
      wrapper.findComponent({ name: 'ElRadioGroup' }).props(),
    ).toMatchObject({
      disabled: true,
      modelValue: 'SPECIFIC_CUSTOMERS',
    });
    const selector = wrapper.findComponent({ name: 'RecipientSelector' });
    expect(selector.props('modelValue')).toEqual([
      { dialCode: '234', id: '21', phone: '8012345678' },
    ]);

    selector.vm.$emit('update:modelValue', [
      { dialCode: '234', id: '21', phone: '8012345678' },
      { dialCode: '1', id: '34', phone: '2025550123' },
    ]);
    await wrapper.vm.$nextTick();
    await options.onConfirm();

    expect(runtime.api.updateAnnouncement).toHaveBeenCalledWith('9', {
      scope: 'SPECIFIC_CUSTOMERS',
      recipientIds: ['21', '34'],
      variants: [{ body: '<p>Body</p>', locale: 'en-US', title: 'Title' }],
    });
  });

  it('allows a disabled Announcement to switch to all Customers and clears recipients', async () => {
    runtime.api.getAnnouncementInfo.mockResolvedValueOnce({
      scope: 'SPECIFIC_CUSTOMERS',
      enabled: false,
      id: '9',
      recipients: [{ dialCode: '234', id: '21', phone: '8012345678' }],
      variants: [{ body: '<p>Body</p>', locale: 'en-US', title: 'Title' }],
    });
    const wrapper = mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    const scope = wrapper.findComponent({ name: 'ElRadioGroup' });
    expect(scope.props('disabled')).toBe(false);

    scope.vm.$emit('update:modelValue', 'ALL_CUSTOMERS');
    await wrapper.vm.$nextTick();
    expect(wrapper.findComponent({ name: 'RecipientSelector' }).exists()).toBe(
      false,
    );
    await options.onConfirm();

    expect(runtime.api.updateAnnouncement).toHaveBeenCalledWith('9', {
      scope: 'ALL_CUSTOMERS',
      recipientIds: [],
      variants: [{ body: '<p>Body</p>', locale: 'en-US', title: 'Title' }],
    });
  });

  it('keeps an edit unavailable after detail loading fails and permits retry', async () => {
    runtime.api.getAnnouncementInfo.mockRejectedValueOnce(
      new Error('load failed'),
    );
    const wrapper = mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');

    await options.onOpenChange(true);
    await options.onConfirm();
    expect(runtime.api.updateAnnouncement).not.toHaveBeenCalled();
    expect(wrapper.findComponent({ name: 'RecipientSelector' }).exists()).toBe(
      false,
    );
    expect(wrapper.get('button').text()).toBe(
      'page.announcement.actions.retry',
    );

    await wrapper.get('button').trigger('click');
    await vi.waitFor(() =>
      expect(runtime.api.getAnnouncementInfo).toHaveBeenCalledTimes(2),
    );
    expect(wrapper.findComponent({ name: 'RecipientSelector' }).exists()).toBe(
      true,
    );
  });

  it('unlocks after an update failure, preserves input, and permits retry', async () => {
    mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    runtime.api.updateAnnouncement.mockRejectedValueOnce(
      new Error('save failed'),
    );

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.updateAnnouncement).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('creates exact locale input and keeps the drawer locked while saving', async () => {
    runtime.drawerData = {};
    const wrapper = mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    wrapper
      .findAllComponents({ name: 'ElInput' })[0]
      ?.vm.$emit('update:modelValue', ' Exact title ');
    wrapper
      .findAllComponents({ name: 'VbenTiptap' })[0]
      ?.vm.$emit('update:modelValue', '<p> Exact body </p>');
    wrapper
      .findComponent({ name: 'ElRadioGroup' })
      .vm.$emit('update:modelValue', 'ALL_CUSTOMERS');
    await wrapper.vm.$nextTick();
    let resolveSave: (() => void) | undefined;
    runtime.api.createAnnouncement.mockReturnValueOnce(
      new Promise<void>((resolve) => {
        resolveSave = resolve;
      }),
    );

    const saving = options.onConfirm();
    await vi.waitFor(() =>
      expect(runtime.api.createAnnouncement).toHaveBeenCalledOnce(),
    );
    expect(runtime.drawerApi.lock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.api.createAnnouncement).toHaveBeenCalledWith({
      scope: 'ALL_CUSTOMERS',
      recipientIds: [],
      variants: [
        {
          body: '<p> Exact body </p>',
          locale: 'en-US',
          title: ' Exact title ',
        },
      ],
    });

    resolveSave?.();
    await saving;
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('distinguishes clean close, cancelled discard, and saved close', async () => {
    mount(AnnouncementForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);

    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenCalledWith(false);

    runtime.equal = false;
    runtime.confirmClose.mockResolvedValueOnce(false);
    await expect(options.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);

    await options.onConfirm();
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenCalledTimes(3);
  });
});
