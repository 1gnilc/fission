/* eslint-disable vue/one-component-per-file -- Local stubs keep the workflow test focused on drawer behavior. */
import type { ImageUploadOptions } from '@vben/plugins/tiptap';

import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import AnnouncementForm from '../modules/form.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

const runtime = vi.hoisted(() => ({
  api: {
    createAnnouncement: vi.fn(),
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
    ElInput: defineComponent({
      name: 'ElInput',
      props: { modelValue: { default: undefined, type: String } },
      emits: ['update:modelValue'],
      render: () => null,
    }),
    ElMessage: runtime.messages,
    ElTabPane: SlotContainer,
    ElTabs: SlotContainer,
  };
});

vi.mock('#/api', () => ({
  ContentApi: { Locales: ['en-US', 'ha-NG', 'yo-NG'] },
  createAnnouncement: runtime.api.createAnnouncement,
  updateAnnouncement: runtime.api.updateAnnouncement,
}));
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_MAX_SIZE: 3 * 1024 * 1024,
  IMAGE_TYPES: ['image/png'],
  uploadImage: runtime.uploadImage,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/views/system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmClose,
}));

describe('announcement form workflow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.equal = true;
    runtime.drawerData = {
      row: {
        id: '9',
        variants: [{ body: '<p>Body</p>', locale: 'en-US', title: 'Title' }],
      },
    };
    runtime.drawerApi.getData.mockImplementation(() => runtime.drawerData);
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.api.createAnnouncement.mockResolvedValue(undefined);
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
