/* eslint-disable vue/one-component-per-file -- Inline stubs keep the page behavior test self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CustomerPage from '../index.vue';

interface CustomerColumn {
  cellRender: {
    attrs?: {
      beforeChange?: (status: boolean, row: { id: string }) => Promise<boolean>;
    };
    name: string;
  };
  field: string;
}

interface CustomerGridConfig {
  gridOptions: {
    columns: CustomerColumn[];
  };
}

interface CustomerAction {
  auth?: string;
  onClick: () => Promise<void>;
  text?: string;
}

function statusColumn(config: CustomerGridConfig): CustomerColumn {
  const column = config.gridOptions.columns.find(
    (item) => item.field === 'status',
  );
  if (!column) throw new Error('Status column is missing');
  return column;
}

const runtime = vi.hoisted(() => ({
  grantedCodes: new Set([
    'customer:password:replace',
    'customer:payment-password:reset',
    'customer:status:update',
  ]),
  actions: [] as CustomerAction[],
  api: {
    getCustomerPage: vi.fn(),
    resetCustomerPaymentPassword: vi.fn(),
    updateCustomerStatus: vi.fn(),
  },
  confirm: vi.fn(),
  gridConfigs: [] as CustomerGridConfig[],
  query: vi.fn(),
}));

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h } = await import('vue');
  const Grid = defineComponent({
    setup(_props, { slots }) {
      return () =>
        h('div', slots.action?.({ row: { id: '7', nickname: 'Ada' } }));
    },
  });
  const Action = defineComponent({
    props: {
      actions: { default: () => [], type: Array },
      dropdownActions: { default: () => [], type: Array },
    },
    setup(props) {
      runtime.actions.push(
        ...[
          ...(props.actions as CustomerAction[]),
          ...(props.dropdownActions as CustomerAction[]),
        ].filter(
          (action) =>
            !action.auth || runtime.grantedCodes.has(String(action.auth)),
        ),
      );
      return () => null;
    },
  });
  return {
    VbenTableAction: Action,
    useVbenVxeGrid: vi.fn((config: CustomerGridConfig) => {
      runtime.gridConfigs.push(config);
      return [Grid, { query: runtime.query }];
    }),
  };
});

vi.mock('../modules/detail.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

vi.mock('../modules/password.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('@vben/access', () => ({
  useAccess: () => ({
    hasAccessByCodes: (codes: string[]) =>
      codes.every((code) => runtime.grantedCodes.has(code)),
  }),
}));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Page = defineComponent({
    setup(_props, { slots }) {
      return () => h('main', slots.default?.());
    },
  });
  const Empty = defineComponent({ render: () => null });
  return {
    Page,
    useVbenDrawer: () => {
      const api: { open: () => typeof api; setData: () => typeof api } = {
        open: () => api,
        setData: () => api,
      };
      api.open = vi.fn(() => api);
      api.setData = vi.fn(() => api);
      return [Empty, api];
    },
  };
});

vi.mock('element-plus', () => ({
  ElMessage: { success: vi.fn() },
  ElMessageBox: { confirm: runtime.confirm },
}));

describe('customer administration page', () => {
  beforeEach(() => {
    runtime.grantedCodes = new Set([
      'customer:password:replace',
      'customer:payment-password:reset',
      'customer:status:update',
    ]);
    runtime.actions.length = 0;
    runtime.gridConfigs.length = 0;
    vi.clearAllMocks();
    runtime.api.getCustomerPage.mockResolvedValue({ list: [], totalCount: 0 });
    runtime.api.resetCustomerPaymentPassword.mockResolvedValue(undefined);
    runtime.api.updateCustomerStatus.mockResolvedValue(undefined);
    runtime.confirm.mockResolvedValue(undefined);
  });

  it('exposes detail as a primary action and credentials in the dropdown', async () => {
    const wrapper = mount(CustomerPage, {
      global: { directives: { access: () => undefined } },
    });
    await flushPromises();

    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.replacePassword',
      'page.customer.actions.resetPaymentPassword',
    ]);
    expect(runtime.actions[1]?.auth).toBe('customer:password:replace');
    expect(runtime.actions[2]?.auth).toBe('customer:payment-password:reset');
    expect(wrapper.text()).not.toContain('create');
    expect(wrapper.text()).not.toContain('remove');
    expect(wrapper.text()).not.toContain('edit');
    wrapper.unmount();
  });

  it('controls each Customer action through its independent access code', async () => {
    runtime.grantedCodes = new Set(['customer:password:replace']);
    let wrapper = mount(CustomerPage);
    await flushPromises();

    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.replacePassword',
    ]);
    const firstConfig = runtime.gridConfigs.at(-1);
    if (!firstConfig) throw new Error('Grid configuration is missing');
    expect(statusColumn(firstConfig).cellRender.name).toBe('CellTag');
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:payment-password:reset']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.resetPaymentPassword',
    ]);
    const secondConfig = runtime.gridConfigs.at(-1);
    if (!secondConfig) throw new Error('Grid configuration is missing');
    expect(statusColumn(secondConfig).cellRender.name).toBe('CellTag');
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:status:update']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
    ]);
    const thirdConfig = runtime.gridConfigs.at(-1);
    if (!thirdConfig) throw new Error('Grid configuration is missing');
    expect(statusColumn(thirdConfig).cellRender.name).toBe('CellSwitch');
    wrapper.unmount();
  });

  it('resets the payment password only after confirmation', async () => {
    const wrapper = mount(CustomerPage);
    await flushPromises();
    const resetAction = runtime.actions.find(
      (action) => action.auth === 'customer:payment-password:reset',
    );
    if (!resetAction) throw new Error('Payment password reset action missing');

    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    await resetAction.onClick();
    expect(runtime.api.resetCustomerPaymentPassword).not.toHaveBeenCalled();

    await resetAction.onClick();
    expect(runtime.api.resetCustomerPaymentPassword).toHaveBeenCalledWith('7');
    wrapper.unmount();
  });

  it('surfaces payment-password reset failure and permits retry', async () => {
    const wrapper = mount(CustomerPage);
    await flushPromises();
    const resetAction = runtime.actions.find(
      (action) => action.auth === 'customer:payment-password:reset',
    );
    if (!resetAction) throw new Error('Payment password reset action missing');

    runtime.api.resetCustomerPaymentPassword.mockRejectedValueOnce(
      new Error('reset failed'),
    );
    await expect(resetAction.onClick()).rejects.toThrow('reset failed');
    expect(runtime.query).not.toHaveBeenCalled();

    await expect(resetAction.onClick()).resolves.toBeUndefined();
    expect(runtime.api.resetCustomerPaymentPassword).toHaveBeenCalledTimes(2);
    expect(runtime.query).toHaveBeenCalledOnce();
    wrapper.unmount();
  });

  it('distinguishes cancellation from request failure and permits retry', async () => {
    const wrapper = mount(CustomerPage);
    const config = runtime.gridConfigs.at(-1);
    if (!config) throw new Error('Grid configuration not captured');
    const beforeChange = statusColumn(config).cellRender.attrs?.beforeChange;
    if (!beforeChange) throw new Error('Status transition hook is missing');
    const row = { id: '7', nickname: 'Ada' };

    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    await expect(beforeChange(false, row)).resolves.toBe(false);
    expect(runtime.api.updateCustomerStatus).not.toHaveBeenCalled();

    runtime.api.updateCustomerStatus.mockRejectedValueOnce(new Error('failed'));
    await expect(beforeChange(false, row)).rejects.toThrow('failed');
    await expect(beforeChange(false, row)).resolves.toBe(true);
    expect(runtime.api.updateCustomerStatus).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('renders status as read-only when the action permission is absent', () => {
    runtime.grantedCodes.clear();
    const wrapper = mount(CustomerPage);
    const config = runtime.gridConfigs.at(-1);
    if (!config) throw new Error('Grid configuration not captured');
    const column = statusColumn(config);
    expect(column.cellRender.name).toBe('CellTag');
    expect(column.cellRender.attrs?.beforeChange).toBeUndefined();
    wrapper.unmount();
  });
});
