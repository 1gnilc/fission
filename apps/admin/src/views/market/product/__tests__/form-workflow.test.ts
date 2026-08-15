/* eslint-disable vue/one-component-per-file -- 局部桩让工作流测试聚焦表单行为。 */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import ProductForm from '../modules/form.vue';

interface CapturedDrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

interface CapturedFormField {
  dependencies?: {
    resolve: (context: { values: Record<string, unknown> }) => unknown;
  };
  fieldName: string;
}

interface CapturedFormOptions {
  schema: CapturedFormField[];
}

const runtime = vi.hoisted(() => ({
  api: {
    createProduct: vi.fn(),
    getImagePage: vi.fn(),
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
}));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent } = await import('vue');
  const Empty = defineComponent({ render: () => null });
  return {
    useVbenDrawer: (options: CapturedDrawerOptions) => {
      runtime.drawerOptions = options;
      return [Empty, runtime.drawerApi];
    },
  };
});

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const Empty = defineComponent({ render: () => null });
  const numberRule = {
    int: () => numberRule,
    max: () => numberRule,
    min: () => numberRule,
  };
  const stringRule = { refine: () => stringRule };
  return {
    useVbenForm: (options: CapturedFormOptions) => {
      runtime.formOptions = options;
      return [Empty, runtime.formApi];
    },
    z: { number: () => numberRule, string: () => stringRule },
  };
});

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('element-plus', () => ({ ElMessage: { success: vi.fn() } }));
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
    runtime.api.getImagePage.mockResolvedValue({
      list: [{ objectKey: 'images/solar.png' }],
    });
    runtime.drawerApi.getData.mockReturnValue({
      amount: '100.00',
      categoryId: '1',
      dailyEarningRate: '1.00',
      id: '2',
      image: 'images/solar.png',
      level: 1,
      name: 'Solar One',
      periodDays: 30,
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
      dailyEarningRate: '1.00',
      image: 'images/solar.png',
      level: 1,
      name: 'Solar One',
      periodDays: 30,
      status: 'ENABLED',
    };
    await drawer.onConfirm();
    expect(runtime.api.createProduct).toHaveBeenCalledWith(runtime.formValues);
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
