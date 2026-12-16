/* eslint-disable vue/one-component-per-file -- 局部桩让工作流测试聚焦表单行为。 */
import type { z } from '#/adapter/form';

import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import ProductForm from '../modules/form.vue';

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
  rules?: string | z.ZodType;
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
  confirmDrawerClose: vi.fn(),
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

vi.mock('#/api', () => runtime.api);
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
vi.mock('../../../system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmDrawerClose,
}));

describe('product form workflow', () => {
  beforeEach(() => {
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
      image: 'images/solar.png',
      imageUrl: 'https://images.example.test/images/solar.png',
      maxActiveOrders: 3,
      name: 'Solar One',
      periodDays: 30,
      priority: 8,
      status: 'ENABLED',
    });
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.setValues.mockImplementation(
      async (values: Record<string, unknown>) => {
        runtime.formValues = { ...values };
      },
    );
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmDrawerClose.mockResolvedValue(true);
    runtime.uploadImage.mockResolvedValue({
      objectKey: 'images/uploaded.png',
      url: 'https://images.example.test/images/uploaded.png',
    });
  });

  it('enforces the numeric bounds and reports localized validation errors', () => {
    const wrapper = shallowMount(ProductForm);
    const form = runtime.formOptions;
    if (!form) throw new Error('Form options were not captured');

    const numberFields = {
      amount: { invalid: [null], valid: [1] },
      dailyEarningRate: { invalid: [null], valid: [1] },
      maxActiveOrders: {
        invalid: [null, 0, 1.5, 2_147_483_648],
        valid: [1, 2_147_483_647],
      },
      periodDays: { invalid: [null], valid: [30] },
      priority: {
        invalid: [null, -1, 0.5, 2_147_483_648],
        valid: [0, 2_147_483_647],
      },
    };
    for (const [fieldName, { invalid, valid }] of Object.entries(
      numberFields,
    )) {
      const rules = form.schema.find(
        (field) => field.fieldName === fieldName,
      )?.rules;
      if (!rules || typeof rules === 'string') {
        throw new Error(`${fieldName} Zod rules were not captured`);
      }
      for (const value of invalid) {
        const result = rules.safeParse(value);
        expect(result.success).toBe(false);
        if (result.success) throw new Error(`${fieldName} accepted ${value}`);
        expect(result.error.issues[0]?.message).toBe(
          `page.marketProduct.validation.${fieldName}`,
        );
      }
      for (const value of valid) {
        expect(rules.safeParse(value).success).toBe(true);
      }
    }

    wrapper.unmount();
  });

  it('loads and updates priority and purchase limit without enabling category changes', async () => {
    const wrapper = shallowMount(ProductForm);
    const drawer = runtime.drawerOptions;
    const form = runtime.formOptions;
    if (!drawer || !form) throw new Error('Form options were not captured');
    await drawer.onOpenChange(true);

    const category = form.schema.find(
      (field) => field.fieldName === 'categoryId',
    );
    expect(
      category?.dependencies?.resolve({ values: runtime.formValues }),
    ).toEqual({
      componentProps: { disabled: true },
    });
    for (const fieldName of [
      'periodDays',
      'amount',
      'dailyEarningRate',
      'maxActiveOrders',
      'priority',
    ]) {
      expect(
        form.schema.find((field) => field.fieldName === fieldName)
          ?.dependencies,
      ).toBeUndefined();
    }
    expect(runtime.formValues).toMatchObject({
      amount: 100,
      dailyEarningRate: 1,
      files: [
        {
          name: 'images/solar.png',
          url: 'https://images.example.test/images/solar.png',
        },
      ],
      maxActiveOrders: 3,
      priority: 8,
    });
    expect(form.wrapperClass).toBe('grid-cols-1');
    expect(
      form.schema.find((field) => field.fieldName === 'files')?.component,
    ).toBe('Upload');
    for (const fieldName of ['amount', 'dailyEarningRate']) {
      expect(
        form.schema.find((field) => field.fieldName === fieldName)?.component,
      ).toBe('InputNumber');
    }
    expect(runtime.api).not.toHaveProperty('getImagePage');

    runtime.formValues.maxActiveOrders = 4;
    runtime.formValues.priority = 12;
    await drawer.onConfirm();
    expect(runtime.api.updateProduct).toHaveBeenCalledWith({
      amount: 100,
      categoryId: '1',
      dailyEarningRate: 1,
      id: '2',
      image: 'images/solar.png',
      maxActiveOrders: 4,
      name: 'Solar One',
      periodDays: 30,
      priority: 12,
      status: 'ENABLED',
    });
    expect(wrapper.emitted('success')).toHaveLength(1);
    wrapper.unmount();
  });

  it('defaults the purchase limit to one and priority to zero on creation', async () => {
    runtime.drawerApi.getData.mockReturnValueOnce({});
    const wrapper = shallowMount(ProductForm);
    const drawer = runtime.drawerOptions;
    if (!drawer) throw new Error('Drawer options were not captured');
    await drawer.onOpenChange(true);

    expect(runtime.formValues).toMatchObject({
      maxActiveOrders: 1,
      priority: 0,
    });
    expect(runtime.formValues).not.toHaveProperty('periodDays');
    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });
    await drawer.onConfirm();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createProduct).not.toHaveBeenCalled();

    runtime.formApi.validate.mockResolvedValueOnce({ valid: true });
    runtime.formValues = {
      ...runtime.formValues,
      amount: 100,
      categoryId: '1',
      dailyEarningRate: 1,
      files: [{ raw: new File(['image'], 'product.png') }],
      image: '',
      name: 'Solar One',
      periodDays: 30,
      status: 'ENABLED',
    };
    await drawer.onConfirm();
    expect(runtime.uploadImage).toHaveBeenCalledOnce();
    expect(runtime.api.createProduct).toHaveBeenCalledWith({
      amount: 100,
      categoryId: '1',
      dailyEarningRate: 1,
      image: 'images/uploaded.png',
      maxActiveOrders: 1,
      name: 'Solar One',
      periodDays: 30,
      priority: 0,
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
    expect(runtime.confirmDrawerClose).toHaveBeenLastCalledWith(false);

    runtime.formValues = { ...runtime.formValues, name: 'Changed' };
    runtime.confirmDrawerClose.mockResolvedValueOnce(false);
    await expect(drawer.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmDrawerClose).toHaveBeenLastCalledWith(true);

    await expect(drawer.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmDrawerClose).toHaveBeenLastCalledWith(true);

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
      expect.objectContaining({ id: '2', name: 'Changed' }),
    );
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
    wrapper.unmount();
  });
});
