/* eslint-disable vue/one-component-per-file -- Local stubs keep the finance option workflows focused. */
import type { Component } from 'vue';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DepositAmountPage from '../deposit-amount/index.vue';
import DepositAmountForm from '../deposit-amount/modules/form.vue';
import PaymentBankPage from '../payment-bank/index.vue';
import PaymentBankForm from '../payment-bank/modules/form.vue';
import PaymentChannelPage from '../payment-channel/index.vue';
import PaymentChannelForm from '../payment-channel/modules/form.vue';
import WithdrawalAmountForm from '../withdrawal-amount/modules/form.vue';

interface FinanceAction {
  auth?: string;
  loading?: boolean;
  onClick?: () => Promise<void> | void;
  popConfirm?: { confirm: () => Promise<void>; title: string };
  text: string;
}

interface DrawerOptions {
  connectedComponent?: Component;
  onBeforeClose?: () => Promise<boolean>;
  onConfirm?: () => Promise<void>;
  onOpenChange?: (open: boolean) => Promise<void>;
}

interface FormField {
  component?: string;
  componentProps?: Record<string, unknown>;
  defaultValue?: unknown;
  dependencies?: {
    resolve: (context: { values: Record<string, unknown> }) => {
      componentProps?: { disabled?: boolean };
      rules?: null | string | StringValidationRule;
    };
  };
  fieldName: string;
  rules?: string | StringValidationRule;
}

interface StringValidationRule {
  safeParse: (value: string) => { success: boolean };
}

interface FormOptions {
  commonConfig?: { labelWidth?: number };
  schema: FormField[];
  wrapperClass?: string;
}

interface GridConfig {
  formOptions?: {
    schema: Array<{ fieldName: string }>;
    submitOnChange: boolean;
  };
  gridOptions: {
    columns: Array<{ field?: string }>;
    pagerConfig?: { enabled?: boolean };
    proxyConfig: {
      ajax: {
        query: (
          context: {
            page: { currentPage: number; pageSize: number };
          },
          filters?: Record<string, unknown>,
        ) => Promise<{
          list: Array<Record<string, unknown>>;
          total: number;
        }>;
      };
    };
  };
}

const runtime = vi.hoisted(() => ({
  accessCodes: [] as string[],
  actions: [] as FinanceAction[],
  alert: vi.fn(),
  api: {
    createDepositAmountOption: vi.fn(),
    createPaymentBank: vi.fn(),
    createPaymentChannel: vi.fn(),
    createWithdrawalAmountOption: vi.fn(),
    getDepositAmountOptions: vi.fn(),
    getPaymentBankPage: vi.fn(),
    getPaymentBanks: vi.fn(),
    getPaymentChannels: vi.fn(),
    importPaymentBanks: vi.fn(),
    queryPaymentChannelMchBalance: vi.fn(),
    getWithdrawalAmountOptions: vi.fn(),
    removeDepositAmountOption: vi.fn(),
    removeWithdrawalAmountOption: vi.fn(),
    updateDepositAmountOption: vi.fn(),
    updatePaymentBank: vi.fn(),
    updatePaymentChannel: vi.fn(),
    updateWithdrawalAmountOption: vi.fn(),
  },
  connectedDrawerApi: {
    open: vi.fn(),
    setData: vi.fn(),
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
    setValues: vi.fn(),
    validate: vi.fn(),
  },
  formOptions: undefined as FormOptions | undefined,
  formValues: {} as Record<string, unknown>,
  gridConfigs: [] as GridConfig[],
  messageError: vi.fn(),
  query: vi.fn(),
  regexMessages: [] as Array<string | undefined>,
  translate: vi.fn((key: string) => key),
}));

runtime.connectedDrawerApi.setData.mockReturnValue(runtime.connectedDrawerApi);

vi.mock('#/api/request', () => ({ requestClient: {} }));
vi.mock('#/api', async () => {
  const { FinanceApi } = await import('#/api/system/finance');
  return { ...runtime.api, FinanceApi };
});
vi.mock('#/locales', () => ({ $t: runtime.translate }));
vi.mock('#/views/system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmClose,
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const createStringRule = () => {
    const checks: Array<(value: string) => boolean> = [];
    const stringRule = {
      refine: (check: (value: string) => boolean) => {
        checks.push(check);
        return stringRule;
      },
      regex: (pattern: RegExp, options?: { message?: string }) => {
        runtime.regexMessages.push(options?.message);
        checks.push((value: string) => pattern.test(value));
        return stringRule;
      },
      safeParse: (value: string) => ({
        success: checks.every((check) => check(value)),
      }),
    };
    return stringRule;
  };
  const numberRule = {
    min: () => numberRule,
    positive: () => numberRule,
  };
  return {
    useVbenForm: (options: FormOptions) => {
      runtime.formOptions = options;
      return [defineComponent({ render: () => null }), runtime.formApi];
    },
    z: { number: () => numberRule, string: createStringRule },
  };
});

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h, onMounted, ref } = await import('vue');
  const Action = defineComponent({
    props: {
      actions: { default: () => [], type: Array },
      dropdownActions: { default: () => [], type: Array },
    },
    setup(props) {
      const actions = [
        ...(props.actions as FinanceAction[]),
        ...(props.dropdownActions as FinanceAction[]),
      ];
      runtime.actions.push(...actions);
      return () =>
        h(
          'div',
          actions.map((action) =>
            h('button', { onClick: () => action.onClick?.() }, action.text),
          ),
        );
    },
  });
  return {
    VbenTableAction: Action,
    useVbenVxeGrid: (config: GridConfig) => {
      runtime.gridConfigs.push(config);
      const rows = ref<Array<Record<string, unknown>>>([]);
      const query = vi.fn(async () => {
        runtime.query();
        const result = await config.gridOptions.proxyConfig.ajax.query(
          { page: { currentPage: 1, pageSize: 20 } },
          {},
        );
        rows.value = result.list;
      });
      const Grid = defineComponent({
        setup(_props, { slots }) {
          onMounted(query);
          return () =>
            h('div', [
              slots['toolbar-tools']?.(),
              ...rows.value.flatMap((row) => [
                slots.providerBankCodes?.({ row }),
                slots.action?.({ row }),
              ]),
            ]);
        },
      });
      return [Grid, { query }];
    },
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Drawer = defineComponent({
    setup(_props, { slots }) {
      return () => h('div', slots.default?.());
    },
  });
  const Button = defineComponent({
    props: { variant: { default: undefined, type: String } },
    emits: ['click'],
    setup(props, { emit, slots }) {
      return () =>
        h(
          'button',
          {
            'data-variant': props.variant,
            onClick: () => emit('click'),
          },
          slots.default?.(),
        );
    },
  });
  return {
    Page: defineComponent({
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    useVbenDrawer: (options: DrawerOptions) => {
      if (options.connectedComponent) {
        return [Drawer, runtime.connectedDrawerApi];
      }
      runtime.drawerOptions = options;
      return [Drawer, runtime.drawerApi];
    },
    VbenButton: Button,
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('@vben/utils', () => ({
  formatDateTime: (value: string) => value,
  isEqual: () => runtime.equal,
  trimToNull: (value: Record<string, unknown>) =>
    Object.fromEntries(
      Object.entries(value).map(([key, item]) => [
        key,
        typeof item === 'string' ? item.trim() || undefined : item,
      ]),
    ),
}));

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const Container = defineComponent({
    setup(_props, { slots }) {
      return () => h('div', slots.default?.());
    },
  });
  const Popover = defineComponent({
    props: { trigger: { default: undefined, type: String } },
    setup(props, { slots }) {
      return () =>
        h('div', { 'data-popover-trigger': props.trigger }, [
          h('div', { 'data-popover-reference': '' }, slots.reference?.()),
          h('div', { 'data-popover-content': '' }, slots.default?.()),
        ]);
    },
  });
  return {
    ElAlert: Container,
    ElButton: Container,
    ElDialog: Container,
    ElInput: Container,
    ElMessage: { error: runtime.messageError, success: vi.fn() },
    ElMessageBox: { alert: runtime.alert },
    ElPopover: Popover,
    ElTag: Container,
  };
});

function mountPage(component: Component) {
  return mount(component, {
    global: {
      config: { errorHandler: vi.fn() },
      directives: {
        access: {
          mounted(_element, binding) {
            runtime.accessCodes.push(String(binding.value));
          },
        },
      },
    },
  });
}

function mountForm(component: Component, data: Record<string, unknown> = {}) {
  runtime.drawerData = data;
  return mount(component);
}

function drawerOptions() {
  const options = runtime.drawerOptions;
  if (!options?.onConfirm || !options.onOpenChange || !options.onBeforeClose) {
    throw new Error('Drawer workflow was not captured');
  }
  return options as Required<
    Pick<DrawerOptions, 'onBeforeClose' | 'onConfirm' | 'onOpenChange'>
  >;
}

function actionWithAuth(auth: string) {
  const action = runtime.actions.find((candidate) => candidate.auth === auth);
  if (!action) throw new Error(`Missing action: ${auth}`);
  return action;
}

describe('finance option resource workflows', () => {
  it('provides user-facing messages for every Decimal regex rule', () => {
    const wrappers = [
      mountForm(DepositAmountForm),
      mountForm(WithdrawalAmountForm),
    ];
    expect(runtime.regexMessages).not.toContain(undefined);
    expect(new Set(runtime.regexMessages)).toEqual(
      new Set([
        'page.finance.validation.nonNegativeAmount',
        'page.finance.validation.positiveAmount',
        'page.finance.validation.positiveIntegerAmount',
      ]),
    );
    wrappers.forEach((wrapper) => wrapper.unmount());
  });

  it('uses the configured Payment Channel label width', () => {
    mountForm(PaymentChannelForm);

    expect(runtime.formOptions?.commonConfig?.labelWidth).toBe(130);
  });

  it('offers every supported Provider when creating a Payment Channel', () => {
    mountForm(PaymentChannelForm);

    const provider = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'provider',
    );
    expect(provider?.componentProps).toMatchObject({
      options: [
        { value: 'nekpay' },
        { value: 'watchpay' },
        { value: 'suppay' },
        { value: 'shpay' },
        { value: 'kakapay' },
      ],
    });
    const appId = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'appId',
    );
    const providerChannelCode = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'providerChannelCode',
    );
    expect(
      appId?.dependencies?.resolve({ values: { provider: 'shpay' } }),
    ).toMatchObject({ if: true });
    expect(
      providerChannelCode?.dependencies?.resolve({
        values: { provider: 'shpay' },
      }),
    ).toMatchObject({ if: false });
  });

  beforeEach(() => {
    vi.clearAllMocks();
    runtime.accessCodes.length = 0;
    runtime.actions.length = 0;
    runtime.drawerData = {};
    runtime.drawerOptions = undefined;
    runtime.equal = true;
    runtime.formOptions = undefined;
    runtime.formValues = {};
    runtime.gridConfigs.length = 0;
    runtime.regexMessages.length = 0;
    runtime.connectedDrawerApi.setData.mockReturnValue(
      runtime.connectedDrawerApi,
    );
    runtime.drawerApi.getData.mockImplementation(() => runtime.drawerData);
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.reset.mockResolvedValue(undefined);
    runtime.formApi.setValues.mockImplementation(async (values) => {
      runtime.formValues = { ...values };
    });
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmClose.mockResolvedValue(true);
    runtime.api.getDepositAmountOptions.mockResolvedValue([
      {
        amount: '100.00',
        createTime: '2026-08-01T00:00:00Z',
        gift: '1.00',
        id: '1',
      },
    ]);
    runtime.api.getPaymentBanks.mockResolvedValue([
      {
        enabled: true,
        id: '9',
        name: 'Original Bank',
        providerBankCodes: [{ bankCode: 'BANK-CODE', provider: 'nekpay' }],
        symbol: 'ORIGINALBANK',
      },
    ]);
    runtime.api.getPaymentBankPage.mockResolvedValue({
      currentPage: 1,
      list: [
        {
          enabled: true,
          id: '9',
          name: 'Original Bank',
          providerBankCodes: [{ bankCode: 'BANK-CODE', provider: 'nekpay' }],
          symbol: 'ORIGINALBANK',
        },
      ],
      pageSize: 20,
      totalCount: 1,
      totalPage: 1,
    });
    runtime.api.getPaymentChannels.mockResolvedValue([
      {
        availableBalance: null,
        collectionEndpoint: 'https://provider.example.test/collection',
        collectionOrderQueryEndpoint: null,
        enabled: true,
        id: '7',
        bankListQueryEndpoint: null,
        mchBalanceQueryEndpoint: null,
        mchId: 'merchant',
        priority: 0,
        provider: 'watchpay',
        providerChannelCode: '520',
        title: 'WatchPay',
        transferEndpoint: 'https://provider.example.test/transfer',
        transferOrderQueryEndpoint: null,
      },
    ]);
  });

  it('gives each list page its own grid and only supported actions', async () => {
    const depositWrapper = mountPage(DepositAmountPage);
    await flushPromises();
    expect(
      runtime.gridConfigs.at(-1)?.gridOptions.columns.map(({ field }) => field),
    ).toEqual(['id', 'amount', 'gift', 'updateTime', 'operation']);
    expect(runtime.accessCodes).toContain('finance:deposit-amount:create');
    expect(actionWithAuth('finance:deposit-amount:update')).toBeDefined();
    depositWrapper.unmount();

    runtime.actions.length = 0;
    const bankWrapper = mountPage(PaymentBankPage);
    await flushPromises();
    expect(runtime.accessCodes).toContain('finance:payment-bank:create');
    expect(runtime.accessCodes).toContain('finance:payment-bank:import');
    expect(
      bankWrapper
        .findAll('button')
        .find(
          (candidate) => candidate.text() === 'page.finance.paymentBank.import',
        )
        ?.attributes('data-variant'),
    ).toBe('outline');
    expect(actionWithAuth('finance:payment-bank:update')).toBeDefined();
    expect(
      runtime.actions.some(
        ({ auth }) => auth === 'finance:payment-bank:remove',
      ),
    ).toBe(false);
    bankWrapper.unmount();
  });

  it.each([true, false, undefined, ''])(
    'maps Payment Bank pagination and status %s through the grid proxy',
    async (enabled) => {
      const wrapper = mountPage(PaymentBankPage);
      await flushPromises();
      const config = runtime.gridConfigs.at(-1);
      if (!config) throw new Error('Payment Bank grid was not captured');
      const list = [
        {
          enabled: typeof enabled === 'boolean' ? enabled : true,
          id: '9',
          name: 'Access Bank',
          providerBankCodes: [{ bankCode: 'NGR044', provider: 'nekpay' }],
          symbol: 'ACCESSBANK',
        },
      ];
      runtime.api.getPaymentBankPage.mockClear();
      runtime.api.getPaymentBankPage.mockResolvedValueOnce({
        currentPage: 3,
        list,
        pageSize: 50,
        totalCount: 81,
        totalPage: 2,
      });

      const result = await config.gridOptions.proxyConfig.ajax.query(
        { page: { currentPage: 3, pageSize: 50 } },
        {
          enabled,
          bankCode: ' NGR044 ',
          name: ' Access ',
          provider: 'nekpay',
          symbol: ' ACCESSBANK ',
        },
      );

      expect(config.gridOptions.pagerConfig).toEqual({});
      expect(config.formOptions?.submitOnChange).toBe(false);
      expect(
        config.formOptions?.schema.map(({ fieldName }) => fieldName),
      ).toEqual(['name', 'symbol', 'bankCode', 'provider', 'enabled']);
      expect(runtime.api.getPaymentBankPage).toHaveBeenCalledWith({
        enabled: typeof enabled === 'boolean' ? enabled : undefined,
        bankCode: 'NGR044',
        currentPage: 3,
        name: 'Access',
        pageSize: 50,
        provider: 'nekpay',
        symbol: 'ACCESSBANK',
      });
      expect(result).toEqual({ list, total: 81 });
      wrapper.unmount();
    },
  );

  it('collapses excess Provider Bank Codes behind an overflow trigger', async () => {
    runtime.api.getPaymentBankPage.mockResolvedValueOnce({
      currentPage: 1,
      list: [
        {
          enabled: true,
          id: '9',
          name: 'Access Bank',
          providerBankCodes: [
            { bankCode: 'NGR044', provider: 'nekpay' },
            { bankCode: 'WATCH-ACCESS-BANK', provider: 'watchpay' },
            { bankCode: '044', provider: 'suppay' },
          ],
          symbol: 'ACCESSBANK',
        },
        {
          enabled: false,
          id: '10',
          name: 'Unrouted Bank',
          providerBankCodes: [],
          symbol: 'UNROUTEDBANK',
        },
      ],
      pageSize: 20,
      totalCount: 2,
      totalPage: 1,
    });

    const wrapper = mountPage(PaymentBankPage);
    await flushPromises();

    const popover = wrapper.get('[data-popover-trigger="click"]');
    expect(popover.get('[data-popover-reference]').text()).toBe('+1');
    const summary = popover.element.parentElement;
    if (!summary) throw new Error('Provider Bank Code summary is missing');
    const inlineText = [...summary.children]
      .filter((child) => child !== popover.element)
      .map((child) => child.textContent)
      .join('\n');
    expect(inlineText).toContain(
      'page.finance.paymentProviders.nekpay: NGR044',
    );
    expect(inlineText).toContain(
      'page.finance.paymentProviders.watchpay: WATCH-ACCESS-BANK',
    );
    expect(inlineText).not.toContain(
      'page.finance.paymentProviders.suppay: 044',
    );
    expect(popover.get('[data-popover-content]').text()).toContain(
      'page.finance.paymentProviders.nekpay: NGR044',
    );
    expect(popover.get('[data-popover-content]').text()).toContain(
      'page.finance.paymentProviders.watchpay: WATCH-ACCESS-BANK',
    );
    expect(popover.get('[data-popover-content]').text()).toContain(
      'page.finance.paymentProviders.suppay: 044',
    );
    expect(
      wrapper.text().split('page.finance.paymentProviders.suppay: 044').length -
        1,
    ).toBe(1);
    expect(runtime.translate).toHaveBeenCalledWith(
      'page.finance.paymentBank.providerCodeCount',
      { count: 3 },
    );
    expect(wrapper.findAll('span').some((node) => node.text() === '-')).toBe(
      true,
    );
    wrapper.unmount();
  });

  it('renders unknown total and frozen Mch balances after an on-demand query', async () => {
    runtime.api.queryPaymentChannelMchBalance.mockResolvedValueOnce({
      availableAmount: '150.00',
      frozenAmount: null,
      queriedAt: '2026-08-20T01:02:03Z',
      totalAmount: null,
    });
    const wrapper = mountPage(PaymentChannelPage);
    await flushPromises();
    const action = runtime.actions.find(
      ({ text }) => text === 'page.finance.paymentChannel.queryBalance',
    );
    if (!action?.onClick) throw new Error('Missing Mch balance query action');

    await action.onClick();
    await flushPromises();

    expect(runtime.api.queryPaymentChannelMchBalance).toHaveBeenCalledWith('7');
    expect(runtime.api.getPaymentChannels).toHaveBeenCalledTimes(2);
    expect(runtime.translate).toHaveBeenCalledWith(
      'page.finance.paymentChannel.balanceUnknown',
    );
    expect(runtime.translate).toHaveBeenCalledWith(
      'page.finance.paymentChannel.balanceResult',
      {
        available: '150.00',
        frozen: 'page.finance.paymentChannel.balanceUnknown',
        total: 'page.finance.paymentChannel.balanceUnknown',
      },
    );
    expect(runtime.alert).toHaveBeenCalledWith(
      'page.finance.paymentChannel.balanceResult',
      'page.finance.paymentChannel.queryBalance',
    );
    wrapper.unmount();
  });

  it('validates, unlocks after failure, and retries a Deposit amount create', async () => {
    const wrapper = mountForm(DepositAmountForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      amount: '99999999999999999.99',
      gift: '50.00',
    };
    runtime.api.createDepositAmountOption.mockRejectedValueOnce(
      new Error('save failed'),
    );

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.createDepositAmountOption).toHaveBeenLastCalledWith({
      amount: '99999999999999999.99',
      gift: '50.00',
    });
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('updates a Payment Bank with its provider routes and preserves its name', async () => {
    mountForm(PaymentBankForm, {
      enabled: true,
      id: '9',
      name: 'Original Bank',
      providerBankCodes: [
        { bankCode: 'BANK-CODE', provider: 'nekpay' },
        { bankCode: '044', provider: 'kakapay' },
      ],
      symbol: 'ORIGINALBANK',
    });
    const options = drawerOptions();
    await options.onOpenChange(true);
    expect(runtime.formValues.nekpayBankCode).toBe('BANK-CODE');
    expect(runtime.formValues.watchpayBankCode).toBe('');
    expect(runtime.formValues.suppayBankCode).toBe('');
    expect(runtime.formValues.kakapayBankCode).toBe('044');

    runtime.formValues.name = 'Updated   Bank';
    await options.onConfirm();
    expect(runtime.api.updatePaymentBank).toHaveBeenCalledWith('9', {
      enabled: true,
      name: 'Updated   Bank',
      providerBankCodes: [
        { bankCode: 'BANK-CODE', provider: 'nekpay' },
        { bankCode: '044', provider: 'kakapay' },
      ],
    });
  });

  it('validates, unlocks after failure, and retries a Payment Bank create', async () => {
    const wrapper = mountForm(PaymentBankForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      enabled: true,
      name: 'Access Bank',
      nekpayBankCode: 'NGR044',
      suppayBankCode: '',
      watchpayBankCode: '',
    };
    runtime.api.createPaymentBank.mockRejectedValueOnce(
      new Error('save failed'),
    );

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.formValues.name).toBe('Access Bank');

    await options.onConfirm();
    expect(runtime.api.createPaymentBank).toHaveBeenLastCalledWith({
      enabled: true,
      name: 'Access Bank',
      providerBankCodes: [{ bankCode: 'NGR044', provider: 'nekpay' }],
    });
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('preserves an enabled bank identity without routing codes', async () => {
    mountForm(PaymentBankForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      enabled: true,
      name: 'Access Bank',
      nekpayBankCode: '',
      suppayBankCode: '',
      watchpayBankCode: '',
    };

    await options.onConfirm();

    expect(runtime.api.createPaymentBank).toHaveBeenCalledWith({
      enabled: true,
      name: 'Access Bank',
      providerBankCodes: [],
    });
    expect(runtime.messageError).not.toHaveBeenCalled();
  });

  it('does not expose or resubmit Payment Channel secrets on edit', async () => {
    mountForm(PaymentChannelForm, {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        'https://provider.example.test/query/collection',
      enabled: true,
      id: '7',
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: 'https://provider.example.test/query/balance',
      mchId: 'merchant',
      priority: 8,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
    const options = drawerOptions();
    await options.onOpenChange(true);

    expect(runtime.formValues.bankListQuerySecret).toBe('');
    expect(runtime.formValues.collectionSecret).toBe('');
    expect(runtime.formValues.collectionOrderQuerySecret).toBe('');
    expect(runtime.formValues.mchBalanceQuerySecret).toBe('');
    expect(runtime.formValues.transferSecret).toBe('');
    expect(runtime.formValues.transferOrderQuerySecret).toBe('');
    expect(runtime.formOptions?.wrapperClass).toBe('grid-cols-1');
    const secretFields = runtime.formOptions?.schema.filter(({ fieldName }) =>
      fieldName.endsWith('Secret'),
    );
    expect(secretFields).toHaveLength(6);
    secretFields?.forEach((field) => {
      expect(field).toMatchObject({
        component: 'Input',
        componentProps: { showPassword: true, type: 'password' },
      });
    });
    await options.onConfirm();
    expect(runtime.api.updatePaymentChannel).toHaveBeenCalledWith('7', {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        'https://provider.example.test/query/collection',
      enabled: true,
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: 'https://provider.example.test/query/balance',
      mchId: 'merchant',
      priority: 8,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
  });

  it('preserves zero as the default Payment Channel Priority', async () => {
    mountForm(PaymentChannelForm);
    const options = drawerOptions();
    await options.onOpenChange(true);

    const priorityField = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'priority',
    );
    expect(priorityField).toMatchObject({
      component: 'InputNumber',
      componentProps: { min: 0, precision: 0 },
      defaultValue: 0,
    });
    expect(runtime.formValues.priority).toBe(0);

    runtime.formValues = {
      ...runtime.formValues,
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionSecret: 'synthetic-collection-secret',
      mchId: 'merchant-test',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferSecret: 'synthetic-transfer-secret',
    };
    await options.onConfirm();

    expect(runtime.api.createPaymentChannel).toHaveBeenCalledWith(
      expect.objectContaining({ priority: 0 }),
    );
  });

  it('creates a Payment Channel with absent Query Capabilities', async () => {
    mountForm(PaymentChannelForm);
    const options = drawerOptions();
    await options.onOpenChange(true);

    expect(runtime.formValues).toMatchObject({
      collectionOrderQueryEndpoint: '',
      collectionOrderQuerySecret: '',
      bankListQueryEndpoint: '',
      mchBalanceQueryEndpoint: '',
      mchBalanceQuerySecret: '',
      transferOrderQueryEndpoint: '',
      transferOrderQuerySecret: '',
    });
    expect(
      runtime.formOptions?.schema
        .filter(({ fieldName }) => fieldName.endsWith('QueryEndpoint'))
        .map(({ component, fieldName }) => ({ component, fieldName })),
    ).toEqual([
      {
        component: 'Input',
        fieldName: 'collectionOrderQueryEndpoint',
      },
      { component: 'Input', fieldName: 'transferOrderQueryEndpoint' },
      { component: 'Input', fieldName: 'mchBalanceQueryEndpoint' },
      { component: 'Input', fieldName: 'bankListQueryEndpoint' },
    ]);
    const queryConfigurationFields = runtime.formOptions?.schema.filter(
      ({ fieldName }) =>
        fieldName.endsWith('QueryEndpoint') ||
        fieldName.endsWith('QuerySecret'),
    );
    expect(queryConfigurationFields).toHaveLength(8);
    queryConfigurationFields?.forEach((field) => {
      expect(field.componentProps ?? {}).not.toHaveProperty('maxlength');
    });
    for (const fieldName of [
      'collectionEndpoint',
      'collectionSecret',
      'transferEndpoint',
      'transferSecret',
    ]) {
      const field = runtime.formOptions?.schema.find(
        (candidate) => candidate.fieldName === fieldName,
      );
      expect(field?.componentProps ?? {}).not.toHaveProperty('maxlength');
    }
    runtime.formValues = {
      ...runtime.formValues,
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionSecret: 'synthetic-collection-secret',
      mchId: 'merchant-test',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferSecret: 'synthetic-transfer-secret',
    };

    await options.onConfirm();

    expect(runtime.api.createPaymentChannel).toHaveBeenCalledWith({
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint: null,
      collectionSecret: 'synthetic-collection-secret',
      enabled: true,
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant-test',
      priority: 0,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
      transferSecret: 'synthetic-transfer-secret',
    });
  });

  it('defines code-point-aware and HTTPS Payment Channel configuration rules', () => {
    mountForm(PaymentChannelForm);
    const requireRule = (
      rules: null | string | StringValidationRule | undefined,
      label: string,
    ) => {
      if (!rules || typeof rules === 'string') {
        throw new Error(`Missing Zod rules for ${label}`);
      }
      return rules;
    };
    const fieldFor = (fieldName: string) => {
      const field = runtime.formOptions?.schema.find(
        (candidate) => candidate.fieldName === fieldName,
      );
      if (!field) throw new Error(`Missing field ${fieldName}`);
      return field;
    };
    const ruleFor = (fieldName: string) =>
      requireRule(fieldFor(fieldName).rules, fieldName);

    const queryEndpointRule = ruleFor('collectionOrderQueryEndpoint');
    const querySecretRule = ruleFor('collectionOrderQuerySecret');
    const collectionEndpointRule = ruleFor('collectionEndpoint');
    const collectionSecretField = fieldFor('collectionSecret');
    const createCollectionSecretRule = requireRule(
      collectionSecretField.dependencies?.resolve({ values: {} }).rules,
      'collectionSecret create',
    );
    const editCollectionSecretRule = requireRule(
      collectionSecretField.dependencies?.resolve({ values: { id: '7' } })
        .rules,
      'collectionSecret edit',
    );
    const endpointPrefix = 'https://provider.example.test/';
    const endpointAtLimit =
      endpointPrefix + 'q'.repeat(512 - endpointPrefix.length);
    const endpointOverLimit = `${endpointAtLimit}q`;

    expect(
      queryEndpointRule.safeParse('https://provider.example.test/query')
        .success,
    ).toBe(true);
    expect(
      queryEndpointRule.safeParse('http://provider.example.test/query').success,
    ).toBe(false);
    expect(querySecretRule.safeParse('𐐀'.repeat(512)).success).toBe(true);
    expect(querySecretRule.safeParse('𐐀'.repeat(513)).success).toBe(false);
    expect(collectionEndpointRule.safeParse(endpointAtLimit).success).toBe(
      true,
    );
    expect(collectionEndpointRule.safeParse(endpointOverLimit).success).toBe(
      false,
    );
    expect(
      collectionEndpointRule.safeParse('http://provider.example.test').success,
    ).toBe(false);
    expect(createCollectionSecretRule.safeParse('').success).toBe(false);
    expect(createCollectionSecretRule.safeParse('𐐀'.repeat(512)).success).toBe(
      true,
    );
    expect(createCollectionSecretRule.safeParse('𐐀'.repeat(513)).success).toBe(
      false,
    );
    expect(editCollectionSecretRule.safeParse('').success).toBe(true);
    expect(editCollectionSecretRule.safeParse('𐐀'.repeat(513)).success).toBe(
      false,
    );
  });

  it('creates configured Payment Channel Query Capabilities as Endpoint and Secret pairs', async () => {
    mountForm(PaymentChannelForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      ...runtime.formValues,
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        ' https://provider.example.test/query/collection ',
      collectionOrderQuerySecret: 'collection-query-secret',
      collectionSecret: 'synthetic-collection-secret',
      bankListQueryEndpoint: ' https://provider.example.test/query/banks ',
      bankListQuerySecret: 'bank-query-secret',
      mchBalanceQueryEndpoint: ' https://provider.example.test/query/balance ',
      mchBalanceQuerySecret: 'balance-query-secret',
      mchId: 'merchant-test',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint:
        ' https://provider.example.test/query/transfer ',
      transferOrderQuerySecret: 'transfer-query-secret',
      transferSecret: 'synthetic-transfer-secret',
    };

    await options.onConfirm();

    expect(runtime.api.createPaymentChannel).toHaveBeenCalledWith(
      expect.objectContaining({
        bankListQueryEndpoint: 'https://provider.example.test/query/banks',
        bankListQuerySecret: 'bank-query-secret',
        collectionOrderQueryEndpoint:
          'https://provider.example.test/query/collection',
        collectionOrderQuerySecret: 'collection-query-secret',
        mchBalanceQueryEndpoint: 'https://provider.example.test/query/balance',
        mchBalanceQuerySecret: 'balance-query-secret',
        transferOrderQueryEndpoint:
          'https://provider.example.test/query/transfer',
        transferOrderQuerySecret: 'transfer-query-secret',
      }),
    );
  });

  it('rejects a new Query Capability without its Secret before locking', async () => {
    mountForm(PaymentChannelForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      ...runtime.formValues,
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        'https://provider.example.test/query/collection',
      collectionSecret: 'synthetic-collection-secret',
      mchId: 'merchant-test',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferSecret: 'synthetic-transfer-secret',
    };

    await options.onConfirm();

    expect(runtime.messageError).toHaveBeenCalledWith(
      'page.finance.paymentChannel.queryPairRequired',
    );
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createPaymentChannel).not.toHaveBeenCalled();
  });

  it('clears an existing Query Capability without resubmitting its Secret', async () => {
    mountForm(PaymentChannelForm, {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        'https://provider.example.test/query/collection',
      enabled: true,
      id: '7',
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant',
      priority: 3,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.collectionOrderQueryEndpoint = '   ';

    await options.onConfirm();

    expect(runtime.api.updatePaymentChannel).toHaveBeenCalledWith('7', {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint: null,
      enabled: true,
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant',
      priority: 3,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
  });

  it('treats a whitespace-only Query Secret as an omitted edit value', async () => {
    mountForm(PaymentChannelForm, {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        'https://provider.example.test/query/collection',
      enabled: true,
      id: '7',
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant',
      priority: 3,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.collectionOrderQuerySecret = '   ';

    await options.onConfirm();

    expect(runtime.api.updatePaymentChannel).toHaveBeenCalledWith('7', {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint:
        'https://provider.example.test/query/collection',
      enabled: true,
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant',
      priority: 3,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
  });

  it('rejects a newly enabled Query Capability on edit without a Secret', async () => {
    mountForm(PaymentChannelForm, {
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionOrderQueryEndpoint: null,
      enabled: true,
      id: '7',
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: 'merchant',
      priority: 3,
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferOrderQueryEndpoint: null,
    });
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.transferOrderQueryEndpoint =
      'https://provider.example.test/query/transfer';

    await options.onConfirm();

    expect(runtime.messageError).toHaveBeenCalledWith(
      'page.finance.paymentChannel.queryPairRequired',
    );
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.updatePaymentChannel).not.toHaveBeenCalled();
  });

  it('rejects a Query Secret without its Endpoint', async () => {
    mountForm(PaymentChannelForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.mchBalanceQuerySecret = 'balance-query-secret';

    await options.onConfirm();

    expect(runtime.messageError).toHaveBeenCalledWith(
      'page.finance.paymentChannel.queryPairRequired',
    );
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.createPaymentChannel).not.toHaveBeenCalled();
  });

  it('validates, unlocks after failure, and retries a Payment Channel create', async () => {
    const wrapper = mountForm(PaymentChannelForm);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      ...runtime.formValues,
      collectionEndpoint: 'https://provider.example.test/collection',
      collectionSecret: 'synthetic-collection-secret',
      enabled: true,
      mchId: 'merchant-test',
      provider: 'nekpay',
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.example.test/transfer',
      transferSecret: 'synthetic-transfer-secret',
    };
    runtime.api.createPaymentChannel.mockRejectedValueOnce(
      new Error('save failed'),
    );

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    expect(runtime.formValues.collectionSecret).toBe(
      'synthetic-collection-secret',
    );

    await options.onConfirm();
    expect(runtime.api.createPaymentChannel).toHaveBeenLastCalledWith(
      expect.objectContaining({
        collectionOrderQueryEndpoint: null,
        bankListQueryEndpoint: null,
        mchBalanceQueryEndpoint: null,
        transferOrderQueryEndpoint: null,
      }),
    );
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('stops both Payment resource creates when validation fails', async () => {
    runtime.formApi.validate.mockResolvedValue({ valid: false });

    const bank = mountForm(PaymentBankForm);
    await drawerOptions().onConfirm();
    expect(runtime.api.createPaymentBank).not.toHaveBeenCalled();
    bank.unmount();

    const channel = mountForm(PaymentChannelForm);
    await drawerOptions().onConfirm();
    expect(runtime.api.createPaymentChannel).not.toHaveBeenCalled();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();
    channel.unmount();
  });

  it('uses the amount-only API contract for Withdrawal options', async () => {
    mountForm(WithdrawalAmountForm, { amount: '250.00', id: '12' });
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.amount = '300.00';
    await options.onConfirm();

    expect(runtime.api.updateWithdrawalAmountOption).toHaveBeenCalledWith(
      '12',
      '300',
    );
  });

  it('delegates dirty close decisions for every mutable resource form', async () => {
    for (const component of [
      DepositAmountForm,
      PaymentBankForm,
      PaymentChannelForm,
    ]) {
      const wrapper = mountForm(component);
      const options = drawerOptions();
      await options.onOpenChange(true);

      runtime.equal = true;
      await expect(options.onBeforeClose()).resolves.toBe(true);
      expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);

      runtime.equal = false;
      runtime.confirmClose.mockResolvedValueOnce(true);
      await expect(options.onBeforeClose()).resolves.toBe(true);
      expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

      runtime.confirmClose.mockResolvedValueOnce(false);
      await expect(options.onBeforeClose()).resolves.toBe(false);
      expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);
      wrapper.unmount();
    }
  });
});
