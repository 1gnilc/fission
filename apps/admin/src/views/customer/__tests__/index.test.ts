/* eslint-disable vue/one-component-per-file -- Inline stubs keep the page behavior test self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { getCurrentTimezone, setCurrentTimezone } from '@vben/utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CustomerPage from '../index.vue';

interface CustomerColumn {
  cellRender?: {
    attrs?: {
      beforeChange?: (status: boolean, row: { id: string }) => Promise<boolean>;
    };
    name: string;
    props?: Record<string, unknown>;
  };
  field: string;
  formatter?: (context: {
    row: { vipExperience: string; vipLevel: number };
  }) => string;
  slots?: { default?: string };
  title?: string;
  titleSuffix?: { content?: string };
}

interface CustomerGridConfig {
  formOptions: { schema: Array<{ fieldName: string }> };
  gridOptions: {
    columns: CustomerColumn[];
    proxyConfig: {
      ajax: {
        query: (
          context: { page: { currentPage: number; pageSize: number } },
          args: Record<string, unknown>,
        ) => Promise<unknown>;
      };
    };
  };
}

interface CustomerAction {
  auth?: string;
  disabled?: boolean;
  loading?: boolean;
  onClick: () => Promise<void>;
  text?: string;
}

interface CustomerDrawerApi {
  open: ReturnType<typeof vi.fn>;
  setData: ReturnType<typeof vi.fn>;
}

type StatusColumn = CustomerColumn & {
  cellRender: NonNullable<CustomerColumn['cellRender']>;
};

function statusColumn(config: CustomerGridConfig): StatusColumn {
  const column = config.gridOptions.columns.find(
    (item) => item.field === 'status',
  );
  if (!column) throw new Error('Status column is missing');
  if (!column.cellRender) throw new Error('Status renderer is missing');
  return column as StatusColumn;
}

function realCustomerColumn(config: CustomerGridConfig): StatusColumn {
  const column = config.gridOptions.columns.find(
    (item) => item.field === 'realCustomer',
  );
  if (!column) throw new Error('Real Customer column is missing');
  if (!column.cellRender) throw new Error('Real Customer renderer is missing');
  return column as StatusColumn;
}

const runtime = vi.hoisted(() => ({
  grantedCodes: new Set([
    'customer:agent:update',
    'customer:balance:add',
    'customer:balance:deduct',
    'customer:daily-earning-rate:update',
    'customer:password:replace',
    'customer:payment-password:reset',
    'customer:real-customer:update',
    'customer:referral-tier:automatic',
    'customer:referral-tier:update',
    'customer:status:update',
    'customer:withdrawal-account:manage',
  ]),
  actions: [] as CustomerAction[],
  api: {
    addCustomerBalance: vi.fn(),
    deductCustomerBalance: vi.fn(),
    enableCustomerAutomaticTier: vi.fn(),
    getCustomerPage: vi.fn(),
    resetCustomerPaymentPassword: vi.fn(),
    updateCustomerAgent: vi.fn(),
    updateCustomerStatus: vi.fn(),
    updateCustomerRealCustomer: vi.fn(),
  },
  confirm: vi.fn(),
  drawerApis: [] as CustomerDrawerApi[],
  gridConfigs: [] as CustomerGridConfig[],
  query: vi.fn(),
  push: vi.fn(),
  row: {
    autoTier: false,
    agent: false,
    directRegistrationCount: '8' as string | undefined,
    id: '7',
    nickname: 'Ada',
    dialCode: '234',
    phone: '8051234582',
    qualifiedCount: '3',
    realCustomer: true,
    countryAbnormal: true,
    everDeposited: true,
    referralTier: 'REGULAR',
    vipExperience: '7500.10',
    vipLevel: 0,
  },
}));

vi.mock('vue-router', () => ({ useRouter: () => ({ push: runtime.push }) }));

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h } = await import('vue');
  const Grid = defineComponent({
    setup(_props, { slots }) {
      return () =>
        h('div', [
          slots.phone?.({ row: runtime.row }),
          slots.directCount?.({ row: runtime.row }),
          slots.action?.({ row: runtime.row }),
        ]);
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

vi.mock('../modules/balance.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

vi.mock('../modules/password.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

vi.mock('../modules/referral-tier.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

vi.mock('../modules/daily-earning-rate.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

vi.mock('../modules/withdrawal-account.vue', async () => {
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
      const api: CustomerDrawerApi = {
        open: vi.fn(),
        setData: vi.fn(),
      };
      api.open = vi.fn(() => api);
      api.setData = vi.fn(() => api);
      runtime.drawerApis.push(api);
      return [Empty, api];
    },
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm },
    ElTag: defineComponent({
      setup(_props, { slots }) {
        return () => h('span', slots.default?.());
      },
    }),
  };
});

describe('customer administration page', () => {
  beforeEach(() => {
    runtime.grantedCodes = new Set([
      'customer:agent:update',
      'customer:balance:add',
      'customer:balance:deduct',
      'customer:daily-earning-rate:update',
      'customer:password:replace',
      'customer:payment-password:reset',
      'customer:real-customer:update',
      'customer:referral-tier:automatic',
      'customer:referral-tier:update',
      'customer:status:update',
      'customer:withdrawal-account:manage',
    ]);
    runtime.actions.length = 0;
    runtime.drawerApis.length = 0;
    runtime.gridConfigs.length = 0;
    runtime.row.autoTier = false;
    runtime.row.agent = false;
    runtime.row.directRegistrationCount = '8';
    runtime.row.referralTier = 'REGULAR';
    vi.clearAllMocks();
    runtime.api.enableCustomerAutomaticTier.mockResolvedValue(undefined);
    runtime.api.getCustomerPage.mockResolvedValue({ list: [], totalCount: 0 });
    runtime.api.resetCustomerPaymentPassword.mockResolvedValue(undefined);
    runtime.api.updateCustomerAgent.mockResolvedValue(undefined);
    runtime.api.updateCustomerStatus.mockResolvedValue(undefined);
    runtime.api.updateCustomerRealCustomer.mockResolvedValue(undefined);
    runtime.confirm.mockResolvedValue(undefined);
  });

  it('opens the selected Customer detail and team members from primary actions', async () => {
    const wrapper = mount(CustomerPage, {
      global: { directives: { access: () => undefined } },
    });
    await flushPromises();

    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.replacePassword',
      'page.customer.actions.resetPaymentPassword',
      'page.customer.actions.setAgent',
      'page.customer.actions.addBalance',
      'page.customer.actions.deductBalance',
      'page.customer.actions.updateReferralTier',
      'page.customer.actions.enableAutomaticTier',
      'page.customer.actions.updateDailyEarningRate',
      'page.customer.actions.manageWithdrawalAccount',
    ]);
    expect(runtime.actions[2]?.auth).toBe('customer:password:replace');
    expect(runtime.actions[3]?.auth).toBe('customer:payment-password:reset');
    expect(runtime.actions[4]?.auth).toBe('customer:agent:update');
    expect(runtime.actions[5]?.auth).toBe('customer:balance:add');
    expect(runtime.actions[6]?.auth).toBe('customer:balance:deduct');
    expect(runtime.actions[7]?.auth).toBe('customer:referral-tier:update');
    expect(runtime.actions[8]?.auth).toBe('customer:referral-tier:automatic');
    expect(runtime.actions[9]?.auth).toBe('customer:daily-earning-rate:update');
    expect(runtime.actions[10]?.auth).toBe(
      'customer:withdrawal-account:manage',
    );

    await runtime.actions[0]?.onClick();
    expect(runtime.drawerApis[0]?.setData).toHaveBeenCalledWith({
      customerId: '7',
    });
    expect(runtime.drawerApis[0]?.open).toHaveBeenCalledOnce();

    await runtime.actions[1]?.onClick();
    expect(runtime.push).toHaveBeenCalledWith({
      name: 'CustomerTeamMembers',
      params: { customerId: '7' },
    });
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
      'page.customer.actions.teamMembers',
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
      'page.customer.actions.teamMembers',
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
      'page.customer.actions.teamMembers',
    ]);
    const thirdConfig = runtime.gridConfigs.at(-1);
    if (!thirdConfig) throw new Error('Grid configuration is missing');
    expect(statusColumn(thirdConfig).cellRender.name).toBe('CellSwitch');
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:agent:update']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.setAgent',
    ]);
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:balance:add']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.addBalance',
    ]);
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:balance:deduct']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.deductBalance',
    ]);
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:referral-tier:update']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.updateReferralTier',
    ]);
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:referral-tier:automatic']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.enableAutomaticTier',
    ]);
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:daily-earning-rate:update']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.updateDailyEarningRate',
    ]);
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.grantedCodes = new Set(['customer:withdrawal-account:manage']);
    wrapper = mount(CustomerPage);
    await flushPromises();
    expect(runtime.actions.map((action) => action.text)).toEqual([
      'page.customer.actions.detail',
      'page.customer.actions.teamMembers',
      'page.customer.actions.manageWithdrawalAccount',
    ]);
    wrapper.unmount();
  });

  it('defines the requested Customer list columns without registration network', () => {
    const wrapper = mount(CustomerPage);
    const config = runtime.gridConfigs.at(-1);
    if (!config) throw new Error('Grid configuration not captured');

    expect(config.gridOptions.columns.map(({ field }) => field)).toEqual([
      'phone',
      'online',
      'referralTier',
      'vipLevel',
      'vipExperience',
      'directRegistrationCount',
      'referrerPhone',
      'balance',
      'computeWalletBalance',
      'computeEarningTotal',
      'depositTotal',
      'withdrawTotal',
      'activeTime',
      'activeIp',
      'realCustomer',
      'status',
      'createTime',
      'operation',
    ]);
    expect(
      config.gridOptions.columns.find(({ field }) => field === 'agent'),
    ).toBeUndefined();
    expect(
      config.gridOptions.columns.find(({ field }) => field === 'referrerPhone')
        ?.title,
    ).toBe('page.customer.table.referrerPhone');
    expect(realCustomerColumn(config).cellRender.props).toMatchObject({
      'aria-label': 'page.customer.table.realCustomer',
    });
    expect(statusColumn(config).cellRender.props).toMatchObject({
      'aria-label': 'page.customer.table.status',
    });
    const directCount = config.gridOptions.columns.find(
      ({ field }) => field === 'directRegistrationCount',
    );
    expect(directCount).toMatchObject({
      slots: { default: 'directCount' },
      title: 'page.customer.table.directCount',
      titleSuffix: {
        content: 'page.customer.table.directCountHint',
      },
    });
    expect(wrapper.text()).toContain('8/3');
    wrapper.unmount();

    runtime.row.directRegistrationCount = undefined;
    const missingCountWrapper = mount(CustomerPage);
    expect(missingCountWrapper.text()).toContain('0/3');
    missingCountWrapper.unmount();
  });

  it('offers every VIP level and sends the Standard member filter as zero', async () => {
    const wrapper = mount(CustomerPage);
    const config = runtime.gridConfigs.at(-1);
    if (!config) throw new Error('Grid configuration not captured');

    const vipFilter = config.formOptions.schema.find(
      ({ fieldName }) => fieldName === 'vipLevel',
    );
    expect(vipFilter).toMatchObject({
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: 'page.vip.standardMember', value: 0 },
          ...Array.from({ length: 10 }, (_, index) => ({
            label: 'page.vip.levelName',
            value: index + 1,
          })),
        ],
      },
    });

    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 1, pageSize: 20 } },
      { vipLevel: 0 },
    );
    expect(runtime.api.getCustomerPage).toHaveBeenLastCalledWith(
      expect.objectContaining({ vipLevel: 0 }),
    );
    const vipLevel = config.gridOptions.columns.find(
      ({ field }) => field === 'vipLevel',
    );
    const vipExperience = config.gridOptions.columns.find(
      ({ field }) => field === 'vipExperience',
    );
    expect(vipLevel?.formatter?.({ row: runtime.row })).toBe(
      'page.vip.standardMember',
    );
    expect(vipExperience?.formatter?.({ row: runtime.row })).toBe('7,500.1');
    wrapper.unmount();
  });

  it('changes agent classification from the Customer action menu', async () => {
    runtime.grantedCodes = new Set(['customer:agent:update']);
    const wrapper = mount(CustomerPage);
    await flushPromises();
    const action = runtime.actions.find(
      ({ auth }) => auth === 'customer:agent:update',
    );
    if (!action) throw new Error('Agent classification action is missing');

    await action.onClick();

    expect(runtime.api.updateCustomerAgent).toHaveBeenCalledWith('7', true);
    expect(runtime.query).toHaveBeenCalledOnce();
    wrapper.unmount();

    runtime.actions.length = 0;
    runtime.row.agent = true;
    const agentWrapper = mount(CustomerPage);
    await flushPromises();
    expect(
      runtime.actions.find(({ auth }) => auth === 'customer:agent:update')
        ?.text,
    ).toBe('page.customer.actions.setNonAgent');
    agentWrapper.unmount();
  });

  it('submits deposit and independent date filters as UTC instants and clears them', async () => {
    const previousTimezone = getCurrentTimezone();
    setCurrentTimezone('Africa/Lagos');
    const wrapper = mount(CustomerPage);
    const config = runtime.gridConfigs.at(-1);
    if (!config) throw new Error('Grid configuration not captured');
    expect(
      config.formOptions.schema.map((field) => field.fieldName),
    ).not.toContain('nickname');
    runtime.api.getCustomerPage.mockResolvedValue({ list: [], totalCount: 0 });
    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 1, pageSize: 20 } },
      {
        everDeposited: false,
        activeRange: ['2026-08-11 13:00:00', undefined],
        registeredRange: [undefined, '2026-08-10 11:00:00'],
      },
    );
    expect(runtime.api.getCustomerPage).toHaveBeenLastCalledWith({
      currentPage: 1,
      pageSize: 20,
      everDeposited: false,
      activeTimeFrom: '2026-08-11T12:00:00.000Z',
      activeTimeTo: undefined,
      createTimeFrom: undefined,
      createTimeTo: '2026-08-10T10:00:00.000Z',
    });
    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 1, pageSize: 20 } },
      {
        activeRange: [],
        registeredRange: [],
      },
    );
    expect(runtime.api.getCustomerPage).toHaveBeenLastCalledWith({
      currentPage: 1,
      pageSize: 20,
      activeTimeFrom: undefined,
      activeTimeTo: undefined,
      createTimeFrom: undefined,
      createTimeTo: undefined,
    });
    wrapper.unmount();
    setCurrentTimezone(previousTimezone);
  });

  it('highlights a deposited Customer in warning yellow when the country is normal', async () => {
    runtime.row.countryAbnormal = false;
    const wrapper = mount(CustomerPage);
    expect(wrapper.find('.customer-list__phone--warning').exists()).toBe(true);
    expect(wrapper.find('.customer-list__phone--danger').exists()).toBe(false);
    wrapper.unmount();
    runtime.row.countryAbnormal = true;
  });

  it('warns on abnormal registration countries and gates the real Customer switch', async () => {
    const wrapper = mount(CustomerPage);
    const config = runtime.gridConfigs.at(-1);
    if (!config) throw new Error('Grid configuration not captured');
    const phone = config.gridOptions.columns.find(
      (column) => column.field === 'phone',
    );
    const realCustomer = realCustomerColumn(config);

    expect(phone?.titleSuffix?.content).toBe('page.customer.table.phoneHint');
    expect(wrapper.find('.customer-list__phone--danger').exists()).toBe(true);
    expect(wrapper.find('.customer-list__phone--warning').exists()).toBe(false);
    expect(realCustomer.cellRender.name).toBe('CellSwitch');
    const beforeChange = realCustomer.cellRender.attrs?.beforeChange;
    if (!beforeChange)
      throw new Error('Real Customer transition hook is missing');
    await expect(beforeChange(false, runtime.row)).resolves.toBe(true);
    expect(runtime.api.updateCustomerRealCustomer).toHaveBeenCalledWith(
      '7',
      false,
    );
    wrapper.unmount();

    runtime.grantedCodes.delete('customer:real-customer:update');
    const readOnlyWrapper = mount(CustomerPage);
    const readOnlyConfig = runtime.gridConfigs.at(-1);
    if (!readOnlyConfig) throw new Error('Grid configuration not captured');
    expect(realCustomerColumn(readOnlyConfig).cellRender.name).toBe('CellTag');
    readOnlyWrapper.unmount();
  });

  it('opens tier editing externally and enables automatic progression for manual rows', async () => {
    const wrapper = mount(CustomerPage);
    await flushPromises();
    const tierAction = runtime.actions.find(
      ({ auth }) => auth === 'customer:referral-tier:update',
    );
    const automaticAction = runtime.actions.find(
      ({ auth }) => auth === 'customer:referral-tier:automatic',
    );
    if (!tierAction || !automaticAction)
      throw new Error('Referral tier actions are missing');

    await tierAction.onClick();
    const tierDrawerApi = runtime.drawerApis[3];
    if (!tierDrawerApi) throw new Error('Referral tier drawer is missing');
    expect(tierDrawerApi.setData).toHaveBeenCalledWith({
      customerId: '7',
      tier: 'REGULAR',
    });
    expect(tierDrawerApi.open).toHaveBeenCalledOnce();

    expect(automaticAction.disabled).toBe(false);
    await automaticAction.onClick();
    expect(runtime.confirm).toHaveBeenCalledOnce();
    expect(runtime.api.enableCustomerAutomaticTier).toHaveBeenCalledWith('7');
    expect(runtime.query).toHaveBeenCalledOnce();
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
