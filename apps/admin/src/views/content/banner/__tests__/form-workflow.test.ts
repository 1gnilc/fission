/* eslint-disable vue/one-component-per-file -- Local stubs keep the Banner drawer workflow test focused. */
import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import BannerForm from '../components/form.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

interface BannerFormValues {
  files?: Array<{ name?: string; raw?: File; url?: string }>;
  id?: string;
  imageObjectKey?: string;
  sort?: number;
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
  api: { createBanner: vi.fn(), updateBanner: vi.fn() },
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
  formValues: {} as BannerFormValues,
  messages: { error: vi.fn(), success: vi.fn(), warning: vi.fn() },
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

vi.mock('@vben/utils', () => ({
  isEqual: () => runtime.equal,
}));

vi.mock('element-plus', () => ({ ElMessage: runtime.messages }));

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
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

vi.mock('#/api/content', () => runtime.api);
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_TYPES: ['image/png'],
  uploadImage: runtime.uploadImage,
  validateImage: vi.fn(),
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));

describe('banner form workflow', () => {
  beforeEach(async () => {
    const { cloneDeep } =
      await vi.importActual<typeof import('@vben/utils')>('@vben/utils');
    vi.clearAllMocks();
    runtime.drawerData = {};
    runtime.equal = true;
    runtime.formOptions = undefined;
    runtime.formValues = {};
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
    runtime.api.createBanner.mockResolvedValue(undefined);
    runtime.api.updateBanner.mockResolvedValue(undefined);
    runtime.confirmClose.mockResolvedValue(true);
  });

  it.each(['replacement', 'removal', 'reopen'])(
    'keeps upload results scoped to the selected image: %s',
    async (action) => {
      const wrapper = mount(BannerForm);
      const drawer = runtime.drawerOptions;
      if (!drawer) throw new Error('Drawer options were not captured');
      await drawer.onOpenChange(true);
      runtime.formValues.imageObjectKey = 'images/original.png';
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
      runtime.api.createBanner.mockRejectedValueOnce(new Error('save failed'));
      await expect(drawer.onConfirm()).rejects.toThrow('save failed');
      expect(runtime.formValues.imageObjectKey).toBe('images/original.png');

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
      expect(runtime.api.createBanner.mock.lastCall?.[0]).toMatchObject({
        imageObjectKey:
          action === 'removal' ? 'images/original.png' : 'images/next.png',
      });
      wrapper.unmount();
    },
  );

  it('retries an unsuccessful image upload before saving the record', async () => {
    const wrapper = mount(BannerForm);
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
    expect(runtime.api.createBanner).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/retried.png',
    });
    await drawer.onConfirm();
    expect(runtime.uploadImage).toHaveBeenCalledTimes(2);
    expect(runtime.api.createBanner).toHaveBeenCalledOnce();
    expect(runtime.api.createBanner.mock.lastCall?.[0]).toMatchObject({
      imageObjectKey: 'images/retried.png',
    });
    wrapper.unmount();
  });

  it('uses the News picture-card contract for the Banner image', () => {
    mount(BannerForm);
    const upload = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'files',
    );

    expect(upload?.component).toBe('Upload');
    expect(
      upload?.dependencies?.resolve({ values: { files: [{}] } }).componentProps,
    ).toEqual({ class: 'banner-form__upload--selected' });
    const onExceed = upload?.componentProps?.onExceed;
    if (typeof onExceed !== 'function') {
      throw new TypeError('Banner image overflow handler is missing');
    }
    Reflect.apply(onExceed, undefined, []);
    expect(runtime.messages.warning).toHaveBeenCalledWith(
      'page.banner.validation.singleImage',
    );
    expect(upload?.renderComponentContent?.().default?.().props).toMatchObject({
      'aria-label': 'page.banner.actions.selectImage',
    });
  });

  it('creates with sort zero, unlocks after failure, and permits retry', async () => {
    const wrapper = mount(BannerForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    expect(runtime.formValues.sort).toBe(0);
    const file = Object.assign(
      new File(['image'], 'banner.png', { type: 'image/png' }),
      { uid: 4 },
    );
    runtime.formValues.files = [{ raw: file }];
    runtime.uploadImage.mockResolvedValue({
      objectKey: 'images/banner.png',
      url: 'https://images.example.test/images/banner.png',
    });
    runtime.api.createBanner.mockRejectedValueOnce(new Error('save failed'));

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.createBanner).toHaveBeenLastCalledWith({
      imageObjectKey: 'images/banner.png',
      sort: 0,
    });
    expect(runtime.uploadImage).toHaveBeenCalledOnce();
    expect(runtime.api.createBanner).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('stops validation and missing-image branches before locking', async () => {
    mount(BannerForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);

    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });
    await options.onConfirm();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.banner.validation.imageRequired',
    );
    expect(runtime.api.createBanner).not.toHaveBeenCalled();
  });

  it('edits the existing Banner without uploading a replacement', async () => {
    runtime.drawerData = {
      row: {
        id: '7',
        imageObjectKey: 'images/existing.png',
        imageUrl: 'https://images.example.test/images/existing.png',
        sort: 4,
      },
    };
    mount(BannerForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    expect(runtime.formValues.files).toEqual([
      {
        name: 'images/existing.png',
        url: 'https://images.example.test/images/existing.png',
      },
    ]);
    await options.onConfirm();

    expect(runtime.uploadImage).not.toHaveBeenCalled();
    expect(runtime.api.updateBanner).toHaveBeenCalledWith('7', {
      imageObjectKey: 'images/existing.png',
      sort: 4,
    });
  });

  it('keeps the drawer locked for the duration of a create request', async () => {
    mount(BannerForm);
    const options = runtime.drawerOptions;
    if (!options) throw new Error('Drawer options were not captured');
    await options.onOpenChange(true);
    runtime.formValues = {
      files: [],
      imageObjectKey: 'images/banner.png',
      sort: 0,
    };
    let resolveSave: (() => void) | undefined;
    runtime.api.createBanner.mockReturnValueOnce(
      new Promise<void>((resolve) => {
        resolveSave = resolve;
      }),
    );

    const saving = options.onConfirm();
    await vi.waitFor(() =>
      expect(runtime.api.createBanner).toHaveBeenCalledOnce(),
    );
    expect(runtime.drawerApi.lock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    resolveSave?.();
    await saving;
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('distinguishes clean close, cancelled discard, and saved close', async () => {
    mount(BannerForm);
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

    runtime.formValues = {
      files: [],
      imageObjectKey: 'images/banner.png',
      sort: 0,
    };
    await options.onConfirm();
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenCalledTimes(3);
  });
});
