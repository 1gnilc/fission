/* eslint-disable vue/one-component-per-file -- Local stubs keep the workflow test focused on drawer behavior. */
import type { ImageUploadOptions } from '@vben/plugins/tiptap';

import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import NewsForm from '../components/form.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

interface FormField {
  component?: string;
  componentProps?: Record<string, unknown>;
  dependencies?: {
    resolve: (context: { values: Record<string, unknown> }) => {
      componentProps?: { class?: string };
    };
  };
  fieldName: string;
  renderComponentContent?: () => { default?: () => { props?: object } };
}

interface FormOptions {
  schema: FormField[];
}

const runtime = vi.hoisted(() => ({
  api: {
    createNews: vi.fn(),
    updateNews: vi.fn(),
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
  formApi: {
    getValues: vi.fn(),
    reset: vi.fn(),
    setFieldValue: vi.fn(),
    setValues: vi.fn(),
    validate: vi.fn(),
  },
  formOptions: undefined as FormOptions | undefined,
  formValues: {} as Record<string, unknown>,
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

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('@vben/utils', () => ({
  formatDateTime: () => '2026-08-01 10:15:30',
  isEqual: () => runtime.equal,
  toUtcInstant: () => '2026-08-01T10:15:30Z',
}));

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

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  return {
    useVbenForm: (options: FormOptions) => {
      runtime.formOptions = options;
      return [defineComponent({ render: () => null }), runtime.formApi];
    },
  };
});

vi.mock('#/api/content', () => ({
  ContentApi: { Locales: ['en-US', 'ha-NG', 'yo-NG'] },
  createNews: runtime.api.createNews,
  updateNews: runtime.api.updateNews,
}));
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_MAX_SIZE: 3 * 1024 * 1024,
  IMAGE_TYPES: ['image/png'],
  uploadImage: runtime.uploadImage,
  validateImage: vi.fn(),
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));

describe('news form workflow', () => {
  beforeEach(async () => {
    const { cloneDeep } =
      await vi.importActual<typeof import('@vben/utils')>('@vben/utils');
    vi.clearAllMocks();
    runtime.equal = true;
    runtime.formOptions = undefined;
    runtime.drawerData = {
      row: {
        coverImageObjectKey: 'images/cover.png',
        coverImageUrl: 'https://images.example.test/images/cover.png',
        id: '7',
        publicationTime: '2026-08-01T10:15:30Z',
        variants: [{ body: '<p>Body</p>', locale: 'en-US', title: 'Title' }],
      },
    };
    runtime.drawerApi.getData.mockImplementation(() => runtime.drawerData);
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.formApi.getValues.mockImplementation(async () =>
      cloneDeep(runtime.formValues),
    );
    runtime.formApi.reset.mockResolvedValue(undefined);
    runtime.formApi.setValues.mockImplementation(async (values) => {
      runtime.formValues = { ...values };
    });
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.api.createNews.mockResolvedValue(undefined);
    runtime.api.updateNews.mockResolvedValue(undefined);
    runtime.confirmClose.mockResolvedValue(true);
  });

  it.each(['replacement', 'removal', 'reopen'])(
    'keeps upload results scoped to the selected image: %s',
    async (action) => {
      const wrapper = mount(NewsForm);
      const drawer = runtime.drawerOptions;
      if (!drawer) throw new Error('Drawer options were not captured');
      await drawer.onOpenChange(true);
      runtime.formValues.coverImageObjectKey = 'images/original.png';
      const file = Object.assign(
        new File(['first image'], 'image.png', {
          type: 'image/png',
        }),
        { uid: 1 },
      );
      runtime.formValues.files = [{ raw: file }];
      runtime.uploadImage.mockResolvedValueOnce({
        objectKey: 'images/first.png',
      });
      runtime.api.updateNews.mockRejectedValueOnce(new Error('save failed'));
      await expect(drawer.onConfirm()).rejects.toThrow('save failed');
      expect(runtime.formValues.coverImageObjectKey).toBe(
        'images/original.png',
      );

      const uploadField = runtime.formOptions?.schema.find(
        (field) => field.fieldName === 'files',
      );
      const props = uploadField?.componentProps;
      if (!props || typeof props === 'function')
        throw new Error('Upload properties missing');
      let selectedFile = file;
      if (action === 'removal') {
        const onRemove = props.onRemove;
        if (typeof onRemove !== 'function')
          throw new Error('Remove handler missing');
        runtime.formValues.files = [];
        Reflect.apply(onRemove, undefined, [{ raw: file }, []]);
      } else {
        if (action === 'replacement') {
          // A different file can have the same name as the previous selection.
          selectedFile = Object.assign(
            new File(['second image'], 'image.png', {
              type: 'image/png',
            }),
            { uid: 2 },
          );
          const onChange = props.onChange;
          if (typeof onChange !== 'function')
            throw new Error('Change handler missing');
          Reflect.apply(onChange, undefined, [
            { raw: selectedFile },
            [{ raw: selectedFile }],
          ]);
        } else {
          await drawer.onOpenChange(false);
          await drawer.onOpenChange(true);
        }
        runtime.formValues.files = [{ raw: selectedFile }];
        runtime.uploadImage.mockResolvedValueOnce({
          objectKey: 'images/next.png',
        });
      }
      await drawer.onConfirm();
      expect(runtime.uploadImage).toHaveBeenCalledTimes(
        action === 'removal' ? 1 : 2,
      );
      expect(runtime.uploadImage).toHaveBeenLastCalledWith(selectedFile);
      expect(runtime.api.updateNews.mock.lastCall?.[1]).toMatchObject({
        coverImageObjectKey:
          action === 'removal' ? 'images/original.png' : 'images/next.png',
      });
      wrapper.unmount();
    },
  );

  it('retries an unsuccessful image upload before saving the record', async () => {
    const wrapper = mount(NewsForm);
    const drawer = runtime.drawerOptions;
    if (!drawer) throw new Error('Drawer options were not captured');
    await drawer.onOpenChange(true);
    const file = Object.assign(
      new File(['image'], 'image.png', { type: 'image/png' }),
      { uid: 3 },
    );
    runtime.formValues.files = [{ raw: file }];
    runtime.uploadImage.mockRejectedValueOnce(new Error('upload failed'));
    await expect(drawer.onConfirm()).rejects.toThrow('upload failed');
    expect(runtime.api.updateNews).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/retried.png',
    });
    await drawer.onConfirm();
    expect(runtime.uploadImage).toHaveBeenCalledTimes(2);
    expect(runtime.api.updateNews).toHaveBeenCalledOnce();
    expect(runtime.api.updateNews.mock.lastCall?.[1]).toMatchObject({
      coverImageObjectKey: 'images/retried.png',
    });
    wrapper.unmount();
  });

  it('uses the system Image picture-card contract for the Cover Image', () => {
    mount(NewsForm);
    const upload = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'files',
    );
    expect(upload?.component).toBe('Upload');
    expect(
      upload?.dependencies?.resolve({ values: { files: [{}] } }).componentProps,
    ).toEqual({ class: 'news-form__upload--selected' });
    const onExceed = upload?.componentProps?.onExceed;
    if (typeof onExceed !== 'function') {
      throw new TypeError('Cover image overflow handler is missing');
    }
    Reflect.apply(onExceed, undefined, []);
    expect(runtime.messages.warning).toHaveBeenCalledWith(
      'page.news.validation.singleImage',
    );
    expect(upload?.renderComponentContent?.().default?.().props).toMatchObject({
      'aria-label': 'page.news.actions.selectImage',
    });
  });

  it('initializes the existing Cover Image inside the picture-card', async () => {
    mount(NewsForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');

    await options.onOpenChange(true);

    expect(runtime.formValues.files).toEqual([
      {
        name: 'images/cover.png',
        url: 'https://images.example.test/images/cover.png',
      },
    ]);
  });

  it('blocks save after a Body upload failure until another upload succeeds', async () => {
    const wrapper = mount(NewsForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    const imageUpload = wrapper
      .findComponent({ name: 'VbenTiptap' })
      .props('imageUpload') as ImageUploadOptions;
    const image = Object.assign(
      new File(['image'], 'body.png', { type: 'image/png' }),
      { uid: 4 },
    );

    runtime.uploadImage.mockRejectedValueOnce(new Error('upload failed'));
    await expect(imageUpload.upload(image)).rejects.toThrow('upload failed');
    await options.onConfirm();

    expect(runtime.api.updateNews).not.toHaveBeenCalled();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.news.messages.bodyImageUploadFailed',
    );

    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/body.png',
      url: 'https://images.example.test/images/body.png',
    });
    await imageUpload.upload(image);
    await options.onConfirm();

    expect(runtime.api.updateNews).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.lock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('stops field and locale validation before locking', async () => {
    mount(NewsForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);

    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });
    await options.onConfirm();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();

    runtime.drawerData = { row: undefined };
    await options.onOpenChange(true);
    await options.onConfirm();
    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.news.validation.variantIncomplete',
    );
    expect(runtime.api.createNews).not.toHaveBeenCalled();
  });

  it('unlocks after an update failure, preserves input, and permits retry', async () => {
    mount(NewsForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    runtime.formValues.files = [
      {
        raw: Object.assign(
          new File(['image'], 'cover.png', { type: 'image/png' }),
          { uid: 5 },
        ),
      },
    ];
    runtime.uploadImage.mockResolvedValue({
      objectKey: 'images/new-cover.png',
    });
    runtime.api.updateNews.mockRejectedValueOnce(new Error('save failed'));

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.updateNews).toHaveBeenCalledTimes(2);
    expect(runtime.uploadImage).toHaveBeenCalledOnce();
    expect(runtime.api.updateNews).toHaveBeenLastCalledWith(
      '7',
      expect.objectContaining({ coverImageObjectKey: 'images/new-cover.png' }),
    );
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('creates exact locale input and keeps the drawer locked while saving', async () => {
    runtime.drawerData = {};
    const wrapper = mount(NewsForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    runtime.formValues = {
      ...runtime.formValues,
      coverImageObjectKey: 'images/cover.png',
      publicationTime: '2026-08-01 10:15:30',
    };
    wrapper
      .findAllComponents({ name: 'ElInput' })[0]
      ?.vm.$emit('update:modelValue', ' Exact title ');
    wrapper
      .findAllComponents({ name: 'VbenTiptap' })[0]
      ?.vm.$emit('update:modelValue', '<p> Exact body </p>');
    await wrapper.vm.$nextTick();
    let resolveSave: (() => void) | undefined;
    runtime.api.createNews.mockReturnValueOnce(
      new Promise<void>((resolve) => {
        resolveSave = resolve;
      }),
    );

    const saving = options.onConfirm();
    await vi.waitFor(() =>
      expect(runtime.api.createNews).toHaveBeenCalledOnce(),
    );
    expect(runtime.drawerApi.lock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.api.createNews).toHaveBeenCalledWith({
      coverImageObjectKey: 'images/cover.png',
      publicationTime: '2026-08-01T10:15:30Z',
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
    mount(NewsForm);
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
