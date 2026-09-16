/* eslint-disable vue/one-component-per-file -- Drawer and icon stubs leave the real form controls under test. */
import { flushPromises, mount } from '@vue/test-utils';

import { globalShareState } from '@vben/common-ui';

import {
  ElInput,
  ElInputNumber,
  ElSelectV2,
  ElSwitch,
  ElUpload,
} from 'element-plus';
import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { initSetupVbenForm } from '#/adapter/form';

import ProductForm from '../components/form.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onOpenChange: (open: boolean) => Promise<void>;
}

const runtime = vi.hoisted(() => ({
  confirmDiscardChanges: vi.fn(),
  drawerOptions: undefined as DrawerOptions | undefined,
  row: {} as Record<string, unknown>,
}));

vi.mock('@vben/common-ui', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@vben/common-ui')>();
  const { defineComponent, h } = await import('vue');
  return {
    ...actual,
    useVbenDrawer: (options: DrawerOptions) => {
      runtime.drawerOptions = options;
      return [
        defineComponent({
          setup:
            (_, { slots }) =>
            () =>
              h('div', slots.default?.()),
        }),
        { getData: () => runtime.row, setState: vi.fn() },
      ];
    },
  };
});

vi.mock('#/api/market', () => ({
  createProduct: vi.fn(),
  getProductCategoryList: vi.fn().mockResolvedValue([]),
  updateProduct: vi.fn(),
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmDiscardChanges,
}));

beforeAll(async () => {
  globalShareState.setComponents({
    Input: ElInput,
    InputNumber: ElInputNumber,
    Select: ElSelectV2,
    Switch: ElSwitch,
    Upload: ElUpload,
  });
  await initSetupVbenForm();
});

beforeEach(() => {
  vi.clearAllMocks();
  runtime.row = {};
  runtime.confirmDiscardChanges.mockResolvedValue(true);
});

describe('product form dirty state with real controls', () => {
  it('closes an untouched create form and still detects edits and reverts', async () => {
    const wrapper = mount(ProductForm);
    try {
      await flushPromises();
      const drawer = runtime.drawerOptions;
      if (!drawer) throw new Error('Drawer options were not captured');
      await drawer.onOpenChange(true);
      await flushPromises();

      await drawer.onBeforeClose();
      expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(false);

      const name = wrapper.get('input[maxlength="100"]');
      await name.setValue('New product');
      await drawer.onBeforeClose();
      expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(true);

      await name.setValue('');
      await drawer.onBeforeClose();
      expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(false);
    } finally {
      wrapper.unmount();
    }
  });

  it('closes an untouched edit form after the upload control initializes', async () => {
    runtime.row = {
      amount: '100.00',
      categoryId: '1',
      dailyEarningRate: '1.00',
      id: '2',
      imageObjectKey: 'images/product.png',
      imageUrl: 'https://images.example.test/images/product.png',
      level: 1,
      name: 'Product',
      periodDays: 30,
      status: 'ENABLED',
    };
    const wrapper = mount(ProductForm);
    try {
      await flushPromises();
      const drawer = runtime.drawerOptions;
      if (!drawer) throw new Error('Drawer options were not captured');
      await drawer.onOpenChange(true);
      await flushPromises();
      await drawer.onBeforeClose();
      expect(runtime.confirmDiscardChanges).toHaveBeenLastCalledWith(false);
    } finally {
      wrapper.unmount();
    }
  });
});
