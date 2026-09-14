/* eslint-disable vue/one-component-per-file -- 局部桩让工作流测试聚焦表单行为。 */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import ProductForm from '../components/form.vue';

interface CapturedDrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

interface CapturedFormField {
  component?: string;
  componentProps?: (() => Record<string, unknown>) | Record<string, unknown>;
  dependencies?: {
    resolve: (context: { values: Record<string, unknown> }) => unknown;
  };
  fieldName: string;
  rules?: unknown;
}

interface CapturedFormOptions {
  schema: CapturedFormField[];
  wrapperClass?: string;
}

const runtime = vi.hoisted(() => ({
  api: {
    createProduct: vi.fn(),
    getProductCategoryList: vi.fn(),
    updateProduct: vi.fn(),
  },
  confirmDiscardChanges: vi.fn(),
  drawerApi: {
    close: vi.fn(),
    getData: vi.fn(),
    lock: vi.fn(),
    setState: vi.fn(),
    unlock: vi.fn(),
  },
  drawerOptions: undefined as CapturedDrawerOptions | undefined,
  formApi: {
    getValues: vi.fn(),
    reset: vi.fn(),
    setValues: vi.fn(),
    validate: vi.fn(),
  },
  formOptions: undefined as CapturedFormOptions | undefined,
  formValues: {} as Record<string, unknown>,
  messages: { error: vi.fn(), success: vi.fn(), warning: vi.fn() },
  uploadImage: vi.fn(),
}));

vi.mock('@vben/common-ui', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@vben/common-ui')>();
  const { defineComponent } = await import('vue');
  const Empty = defineComponent({ render: () => null });
  return {
    ...actual,
    useVbenDrawer: (options: CapturedDrawerOptions) => {
      runtime.drawerOptions = options;
      return [Empty, runtime.drawerApi];
    },
  };
});

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const actual =
    await vi.importActual<typeof import('#/adapter/form')>('#/adapter/form');
  const Empty = defineComponent({ render: () => null });
  return {
    createRequiredNumberRule: actual.createRequiredNumberRule,
    useVbenForm: (options: CapturedFormOptions) => {
      runtime.formOptions = options;
      return [Empty, runtime.formApi];
    },
    z: actual.z,
  };
});

vi.mock('#/api/market', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});
vi.mock('@vben/utils', () => ({
  isEqual: (left: unknown, right: unknown) =>
    JSON.stringify(left) === JSON.stringify(right),
}));
vi.mock('element-plus', () => ({ ElMessage: runtime.messages }));
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_TYPES: ['image/png'],
  uploadImage: runtime.uploadImage,
  validateImage: vi.fn(),
}));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmDiscardChanges,
}));

describe('product form workflow', () => {
  beforeEach(async () => {
    const { cloneDeep } =
      await vi.importActual<typeof import('@vben/utils')>('@vben/utils');
    vi.clearAllMocks();
    runtime.formValues = {};
    runtime.api.getProductCategoryList.mockResolvedValue([
      { code: 'SOLAR', id: '1', name: 'Solar' },
    ]);
    runtime.drawerApi.getData.mockReturnValue({
      amount: '100.00',
      categoryId: '1',
      dailyEarningRate: '1.00',
      id: '2',
      imageObjectKey: 'images/solar.png',
      imageUrl: 'https://images.example.test/images/solar.png',
      level: 1,
      name: 'Solar One',
      periodDays: 30,
      status: 'ENABLED',
    });
    runtime.formApi.getValues.mockImplementation(async () =>
      cloneDeep(runtime.formValues),
    );
    runtime.formApi.setValues.mockImplementation(
      async (values: Record<string, unknown>) => {
        runtime.formValues = { ...values };
      },
    );
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmDiscardChanges.mockResolvedValue(true);
    runtime.uploadImage.mockResolvedValue({
      objectKey: 'images/uploaded.png',
      url: 'https://images.example.test/images/uploaded.png',
    });
  });

  it.each(['replacement', 'removal', 'reopen'])(
    'keeps upload results scoped to the selected image: %s',
    async (action) => {
      const wrapper = shallowMount(ProductForm);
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
      runtime.api.updateProduct.mockRejectedValueOnce(new Error('save failed'));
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
      expect(runtime.api.updateProduct.mock.lastCall?.[0]).toMatchObject({
        imageObjectKey:
          action === 'removal' ? 'images/original.png' : 'images/next.png',
      });
      wrapper.unmount();
    },
  );

  it('retries an unsuccessful image upload before saving the record', async () => {
    const wrapper = shallowMount(ProductForm);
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
    expect(runtime.api.updateProduct).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/retried.png',
    });
    await drawer.onConfirm();
    expect(runtime.uploadImage).toHaveBeenCalledTimes(2);
    expect(runtime.api.updateProduct).toHaveBeenCalledOnce();
    expect(runtime.api.updateProduct.mock.lastCall?.[0]).toMatchObject({
      imageObjectKey: 'images/retried.png',
    });
    wrapper.unmount();
  });

  it('reports localized validation when number controls emit null', () => {
    const wrapper = shallowMount(ProductForm);
    const form = runtime.formOptions;
    if (!form) throw new Error('Form options were not captured');

    const validationKeysByField = {
      amount: 'page.marketProduct.validation.amount',
      dailyEarningRate: 'page.marketProduct.validation.dailyEarningRate',
      level: 'page.marketProduct.validation.level',
      periodDays: 'page.marketProduct.validation.periodDays',
    };
    for (const [fieldName, message] of Object.entries(validationKeysByField)) {
      const rules = form.schema.find(
        (field) => field.fieldName === fieldName,
      )?.rules;
      if (
        !rules ||
        typeof rules !== 'object' ||
        !('safeParse' in rules) ||
        typeof rules.safeParse !== 'function'
      ) {
        throw new Error(`${fieldName} Zod rules were not captured`);
      }
      const result = rules.safeParse(null);
      expect(result.success).toBe(false);
      if (result.success) throw new Error(`${fieldName} accepted null`);
      expect(result.error.issues[0]?.message).toBe(message);
    }

    wrapper.unmount();
  });

  it('disables only permanently immutable edit fields', async () => {
    const wrapper = shallowMount(ProductForm);
    const drawer = runtime.drawerOptions;
    const form = runtime.formOptions;
    if (!drawer || !form) throw new Error('Form options were not captured');
    await drawer.onOpenChange(true);

    const category = form.schema.find(
      (field) => field.fieldName === 'categoryId',
    );
    const level = form.schema.find((field) => field.fieldName === 'level');
    for (const field of [category, level]) {
      if (!field?.dependencies) {
        throw new Error('Immutable field dependencies were not captured');
      }
      expect(
        field.dependencies.resolve({ values: runtime.formValues }),
      ).toEqual({
        componentProps: { disabled: true },
      });
    }
    for (const fieldName of ['periodDays', 'amount', 'dailyEarningRate']) {
      expect(
        form.schema.find((field) => field.fieldName === fieldName)
          ?.dependencies,
      ).toBeUndefined();
    }
    expect(runtime.formValues).toMatchObject({
      amount: '100.00',
      dailyEarningRate: '1.00',
      files: [
        {
          name: 'images/solar.png',
          url: 'https://images.example.test/images/solar.png',
        },
      ],
    });
    expect(form.wrapperClass).toBe('grid-cols-1');
    expect(
      form.schema.find((field) => field.fieldName === 'files')?.component,
    ).toBe('Upload');
    for (const fieldName of ['amount', 'dailyEarningRate']) {
      expect(
        form.schema.find((field) => field.fieldName === fieldName)?.component,
      ).toBe('Input');
    }
    expect(runtime.api).not.toHaveProperty('getImagePage');

    await drawer.onConfirm();
    expect(runtime.api.updateProduct).toHaveBeenCalledWith(
      expect.objectContaining({ categoryId: '1', id: '2', level: 1 }),
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
    wrapper.unmount();
  });

  it('does not default required level or period and stops invalid submission', async () => {
    runtime.drawerApi.getData.mockReturnValueOnce({});
    const wrapper = shallowMount(ProductForm);
    const drawer = runtime.drawerOptions;
    if (!drawer) throw new Error('Drawer options were not captured');
    await drawer.onOpenChange(true);

    expect(runtime.formValues).not.toHaveProperty('level');
    expect(runtime.formValues).not.toHaveProperty('periodDays');
    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });
    await drawer.onConfirm();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createProduct).not.toHaveBeenCalled();

    runtime.formApi.validate.mockResolvedValueOnce({ valid: true });
    runtime.formValues = {
      amount: '100.00',
      categoryId: '1',
      dailyEarningRate: '1',
      files: [
        { raw: Object.assign(new File(['image'], 'product.png'), { uid: 4 }) },
      ],
      imageObjectKey: '',
      level: 1,
      name: 'Solar One',
      periodDays: 30,
      status: 'ENABLED',
    };
    await drawer.onConfirm();
    expect(runtime.uploadImage).toHaveBeenCalledOnce();
    expect(runtime.api.createProduct).toHaveBeenCalledWith({
      amount: '100.00',
      categoryId: '1',
      dailyEarningRate: '1',
      imageObjectKey: 'images/uploaded.png',
      level: 1,
      name: 'Solar One',
      periodDays: 30,
      status: 'ENABLED',
    });
    expect(wrapper.emitted('success')).toHaveLength(1);
    wrapper.unmount();
  });

  it('unlocks after failure, protects dirty input, and allows retry', async () => {
    const wrapper = shallowMount(ProductForm);
    const drawer = runtime.drawerOptions;
    if (!drawer) throw new Error('Drawer options were not captured');
    await drawer.onOpenChange(true);

    await expect(drawer.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(false);

    runtime.formValues = {
      ...runtime.formValues,
      name: 'Changed',
      files: [
        {
          raw: Object.assign(
            new File(['image'], 'product.png', { type: 'image/png' }),
            { uid: 5 },
          ),
        },
      ],
    };
    runtime.confirmDiscardChanges.mockResolvedValueOnce(false);
    await expect(drawer.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(true);

    await expect(drawer.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(true);

    runtime.api.updateProduct.mockRejectedValueOnce(
      new Error('request failed'),
    );
    await expect(drawer.onConfirm()).rejects.toThrow('request failed');
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.formValues).toMatchObject({ name: 'Changed' });
    expect(wrapper.emitted('success')).toBeUndefined();

    runtime.api.updateProduct.mockResolvedValueOnce(null);
    await drawer.onConfirm();
    expect(runtime.api.updateProduct).toHaveBeenLastCalledWith(
      expect.objectContaining({
        id: '2',
        name: 'Changed',
        imageObjectKey: 'images/uploaded.png',
      }),
    );
    expect(runtime.uploadImage).toHaveBeenCalledOnce();
    expect(runtime.api.updateProduct).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
    wrapper.unmount();
  });
});
