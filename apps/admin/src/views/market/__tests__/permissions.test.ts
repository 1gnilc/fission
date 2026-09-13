/* eslint-disable vue/one-component-per-file -- 内联桩用于暴露经过权限过滤的 Market 操作。 */
import type { Component } from 'vue';

import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CategoryPage from '../category/index.vue';
import ProductPage from '../product/index.vue';

interface MarketAction {
  auth?: string;
}

const runtime = vi.hoisted(() => ({
  actions: [] as string[],
  grantedCodes: new Set<string>(),
}));

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h } = await import('vue');
  const Grid = defineComponent({
    setup(_props, { slots }) {
      return () =>
        h('div', [
          slots['toolbar-tools']?.(),
          slots.action?.({ row: { id: '1', name: 'Market item' } }),
        ]);
    },
  });
  const VbenTableAction = defineComponent({
    props: {
      actions: { default: () => [], type: Array },
      dropdownActions: { default: () => [], type: Array },
    },
    setup(props) {
      runtime.actions.push(
        ...[
          ...(props.actions as MarketAction[]),
          ...(props.dropdownActions as MarketAction[]),
        ]
          .filter(
            (action) =>
              action.auth && runtime.grantedCodes.has(String(action.auth)),
          )
          .map((action) => String(action.auth)),
      );
      return () => null;
    },
  });
  return {
    VbenTableAction,
    useVbenVxeGrid: () => [Grid, { query: vi.fn() }],
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Empty = defineComponent({ render: () => null });
  return {
    Page: defineComponent({
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    VbenButton: defineComponent({
      setup(_props, { slots }) {
        return () => h('button', slots.default?.());
      },
    }),
    useVbenDrawer: () => [Empty, { open: vi.fn(), setData: vi.fn() }],
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('element-plus', async () => {
  const { defineComponent } = await import('vue');
  const Empty = defineComponent({ render: () => null });
  return { ElImage: Empty, ElMessage: { success: vi.fn() }, ElTag: Empty };
});

vi.mock('#/api/market', () => ({
  getProductCategoryList: vi.fn(),
  getProductPage: vi.fn(),
  removeProduct: vi.fn(),
  removeProductCategory: vi.fn(),
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('../category/data', () => ({ useColumns: () => [] }));
vi.mock('../product/data', () => ({
  useColumns: () => [],
  useGridFormSchema: () => [],
}));
vi.mock('../category/components/form.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});
vi.mock('../product/components/form.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

describe('market management permissions', () => {
  beforeEach(() => {
    runtime.actions = [];
    runtime.grantedCodes.clear();
  });

  it.each([
    [CategoryPage, 'market:category', 'page.marketCategory.actions.create'],
    [ProductPage, 'market:product', 'page.marketProduct.actions.create'],
  ])(
    'shows and hides %s actions from the granted codes',
    (page: Component, prefix: string, createText: string) => {
      const directive = {
        mounted(element: HTMLElement, binding: { value: string }) {
          if (!runtime.grantedCodes.has(binding.value)) element.remove();
        },
      };

      const denied = mount(page, {
        global: { directives: { access: directive } },
      });
      expect(denied.text()).not.toContain(createText);
      expect(runtime.actions).toEqual([]);
      denied.unmount();

      runtime.grantedCodes.add(`${prefix}:create`);
      runtime.grantedCodes.add(`${prefix}:update`);
      runtime.grantedCodes.add(`${prefix}:remove`);
      runtime.actions = [];
      const allowed = mount(page, {
        global: { directives: { access: directive } },
      });
      expect(allowed.text()).toContain(createText);
      expect(runtime.actions).toEqual([`${prefix}:update`, `${prefix}:remove`]);
      allowed.unmount();
    },
  );
});
