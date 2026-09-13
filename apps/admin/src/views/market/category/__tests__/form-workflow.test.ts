/* eslint-disable vue/one-component-per-file -- 局部桩让工作流测试聚焦表单行为。 */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CategoryForm from '../components/form.vue';

interface CapturedDrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

interface CapturedFormOptions {
  schema: Array<{
    componentProps?: { parser?: (value: string) => string };
    fieldName: string;
  }>;
}

const runtime = vi.hoisted(() => ({
  api: {
    createProductCategory: vi.fn(),
    updateProductCategory: vi.fn(),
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
  const rule = { refine: () => rule };
  return {
    useVbenForm: (options: CapturedFormOptions) => {
      runtime.formOptions = options;
      return [Empty, runtime.formApi];
    },
    z: { string: () => rule },
  };
});

vi.mock('#/api/market', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('element-plus', () => ({ ElMessage: { success: vi.fn() } }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmDiscardChanges,
}));

describe('product category form workflow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.formValues = {};
    runtime.drawerApi.getData.mockReturnValue({});
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.setValues.mockImplementation(
      async (values: Record<string, unknown>) => {
        runtime.formValues = { ...values };
      },
    );
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmDiscardChanges.mockResolvedValue(true);
  });

  it('creates, edits, and keeps failed input available for retry', async () => {
    const wrapper = shallowMount(CategoryForm);
    const drawer = runtime.drawerOptions;
    if (!drawer) throw new Error('Drawer options were not captured');

    await drawer.onOpenChange(true);
    runtime.formValues = { code: 'device', name: 'Device' };
    await drawer.onConfirm();
    expect(runtime.api.createProductCategory).toHaveBeenCalledWith({
      code: 'device',
      name: 'Device',
    });
    expect(wrapper.emitted('success')).toHaveLength(1);

    runtime.drawerApi.getData.mockReturnValue({
      code: 'SOLAR',
      id: '1',
      name: 'Solar',
    });
    await drawer.onOpenChange(true);
    runtime.api.updateProductCategory.mockRejectedValueOnce(
      new Error('request failed'),
    );
    await expect(drawer.onConfirm()).rejects.toThrow('request failed');
    expect(runtime.drawerApi.close).toHaveBeenCalledTimes(1);
    expect(runtime.drawerApi.unlock).toHaveBeenCalledTimes(2);
    expect(wrapper.emitted('success')).toHaveLength(1);

    runtime.api.updateProductCategory.mockResolvedValueOnce(null);
    await drawer.onConfirm();
    expect(runtime.api.updateProductCategory).toHaveBeenCalledWith({
      code: 'SOLAR',
      id: '1',
      name: 'Solar',
    });
    expect(runtime.drawerApi.close).toHaveBeenCalledTimes(2);
    expect(wrapper.emitted('success')).toHaveLength(2);
    wrapper.unmount();
  });

  it('keeps lowercase category codes unchanged in the form model', () => {
    const wrapper = shallowMount(CategoryForm);
    const codeField = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'code',
    );

    expect(codeField?.componentProps?.parser).toBeUndefined();
    wrapper.unmount();
  });

  it('stops invalid submissions and protects unsaved changes', async () => {
    shallowMount(CategoryForm);
    const drawer = runtime.drawerOptions;
    if (!drawer) throw new Error('Drawer options were not captured');
    await drawer.onOpenChange(true);
    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });

    await drawer.onConfirm();

    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createProductCategory).not.toHaveBeenCalled();

    await expect(drawer.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(false);

    runtime.formValues = { code: 'SOLAR', name: 'Changed' };
    runtime.confirmDiscardChanges.mockResolvedValueOnce(false);
    await expect(drawer.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(true);

    await expect(drawer.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(true);
  });
});
