/* eslint-disable vue/one-component-per-file -- Local stubs keep the finance option workflows focused. */
import type { Component } from 'vue';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DepositAmountPage from '../deposit-amount/index.vue';
import DepositAmountForm from '../deposit-amount/modules/form.vue';
import DepositChannelForm from '../deposit-channel/modules/form.vue';
import WithdrawalAmountForm from '../withdrawal-amount/modules/form.vue';
import WithdrawalBankPage from '../withdrawal-bank/index.vue';
import WithdrawalBankForm from '../withdrawal-bank/modules/form.vue';

interface FinanceAction {
  auth?: string;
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
  dependencies?: {
    resolve: (context: { values: Record<string, unknown> }) => {
      componentProps?: { disabled?: boolean };
      rules?: null | string;
    };
  };
  fieldName: string;
}

interface FormOptions {
  schema: FormField[];
  wrapperClass?: string;
}

interface GridConfig {
  gridOptions: {
    columns: Array<{ field?: string }>;
    proxyConfig: {
      ajax: {
        query: () => Promise<{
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
  api: {
    createDepositAmountOption: vi.fn(),
    createDepositChannel: vi.fn(),
    createWithdrawalAmountOption: vi.fn(),
    createWithdrawalBank: vi.fn(),
    getDepositAmountOptions: vi.fn(),
    getDepositChannels: vi.fn(),
    getWithdrawalAmountOptions: vi.fn(),
    getWithdrawalBanks: vi.fn(),
    removeDepositAmountOption: vi.fn(),
    removeDepositChannel: vi.fn(),
    removeWithdrawalAmountOption: vi.fn(),
    removeWithdrawalBank: vi.fn(),
    updateDepositAmountOption: vi.fn(),
    updateDepositChannel: vi.fn(),
    updateWithdrawalAmountOption: vi.fn(),
    updateWithdrawalBank: vi.fn(),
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
  query: vi.fn(),
  regexMessages: [] as Array<string | undefined>,
}));

runtime.connectedDrawerApi.setData.mockReturnValue(runtime.connectedDrawerApi);

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/views/system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmClose,
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const stringRule = {
    regex: (_pattern: RegExp, options?: { message?: string }) => {
      runtime.regexMessages.push(options?.message);
      return stringRule;
    },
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
    z: { number: () => numberRule, string: () => stringRule },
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
        const result = await config.gridOptions.proxyConfig.ajax.query();
        rows.value = result.list;
      });
      const Grid = defineComponent({
        setup(_props, { slots }) {
          onMounted(query);
          return () =>
            h('div', [
              slots['toolbar-tools']?.(),
              ...rows.value.map((row) => slots.action?.({ row })),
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
    emits: ['click'],
    setup(_props, { emit, slots }) {
      return () =>
        h('button', { onClick: () => emit('click') }, slots.default?.());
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
}));

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const Container = defineComponent({
    setup(_props, { slots }) {
      return () => h('div', slots.default?.());
    },
  });
  return {
    ElAlert: Container,
    ElButton: Container,
    ElMessage: { success: vi.fn() },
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
      mountForm(DepositChannelForm),
      mountForm(WithdrawalAmountForm),
    ];
    expect(runtime.regexMessages).not.toContain(undefined);
    expect(new Set(runtime.regexMessages)).toEqual(
      new Set([
        'page.finance.validation.nonNegativeAmount',
        'page.finance.validation.positiveAmount',
      ]),
    );
    wrappers.forEach((wrapper) => wrapper.unmount());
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
    runtime.api.getWithdrawalBanks.mockResolvedValue([
      { code: 'BANK-CODE', id: '9', name: 'Original Bank', status: true },
    ]);
  });

  it('gives each list page its own grid, access codes, and confirmed removal', async () => {
    const depositWrapper = mountPage(DepositAmountPage);
    await flushPromises();
    expect(
      runtime.gridConfigs.at(-1)?.gridOptions.columns.map(({ field }) => field),
    ).toEqual(['id', 'amount', 'gift', 'updateTime', 'operation']);
    expect(runtime.accessCodes).toContain('finance:deposit-amount:create');
    expect(actionWithAuth('finance:deposit-amount:update')).toBeDefined();
    depositWrapper.unmount();

    runtime.actions.length = 0;
    const bankWrapper = mountPage(WithdrawalBankPage);
    await flushPromises();
    const remove = actionWithAuth('finance:withdrawal-bank:remove');
    expect(remove.popConfirm).toBeDefined();
    await remove.popConfirm?.confirm();
    expect(runtime.api.removeWithdrawalBank).toHaveBeenCalledWith('9');
    expect(runtime.query).toHaveBeenCalledTimes(3);
    bankWrapper.unmount();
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

  it('keeps the Withdrawal Bank code immutable and normalizes its name', async () => {
    mountForm(WithdrawalBankForm, {
      code: 'BANK-CODE',
      id: '9',
      name: 'Original Bank',
      status: true,
    });
    const options = drawerOptions();
    await options.onOpenChange(true);
    const codeField = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'code',
    );
    expect(
      codeField?.dependencies?.resolve({ values: { id: '9' } }).componentProps,
    ).toMatchObject({ disabled: true });

    runtime.formValues.name = '  Updated   Bank  ';
    await options.onConfirm();
    expect(runtime.api.updateWithdrawalBank).toHaveBeenCalledWith('9', {
      code: 'BANK-CODE',
      name: 'Updated Bank',
      status: true,
    });
  });

  it('does not expose or resubmit the Deposit Channel secret on edit', async () => {
    mountForm(DepositChannelForm, {
      code: 'provider',
      gateway: 'https://gateway.example.test',
      id: '7',
      maxAmount: '1000.00',
      minAmount: '10.00',
      name: 'Provider',
      status: true,
      title: 'Provider Pay',
    });
    const options = drawerOptions();
    await options.onOpenChange(true);

    expect(runtime.formValues.secret).toBe('');
    expect(runtime.formValues.maxAmount).toBe('1000.00');
    expect(runtime.formValues.minAmount).toBe('10.00');
    expect(runtime.formOptions?.wrapperClass).toBe('grid-cols-1');
    const secretField = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'secret',
    );
    expect(secretField).toMatchObject({
      component: 'Input',
      componentProps: { rows: 4, type: 'textarea' },
    });
    expect(
      secretField?.dependencies?.resolve({ values: { id: '7' } }).rules,
    ).toBeNull();
    expect(secretField?.dependencies?.resolve({ values: {} }).rules).toBe(
      'required',
    );
    await options.onConfirm();
    expect(runtime.api.updateDepositChannel).toHaveBeenCalledWith('7', {
      code: 'provider',
      gateway: 'https://gateway.example.test',
      maxAmount: '1000.00',
      minAmount: '10.00',
      name: 'Provider',
      status: true,
      title: 'Provider Pay',
    });
  });

  it('uses the amount-only API contract for Withdrawal options', async () => {
    mountForm(WithdrawalAmountForm, { amount: '250.00', id: '12' });
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.amount = '300.00';
    await options.onConfirm();

    expect(runtime.api.updateWithdrawalAmountOption).toHaveBeenCalledWith(
      '12',
      '300.00',
    );
  });

  it('delegates dirty close decisions to the shared drawer guard', async () => {
    mountForm(DepositAmountForm);
    const options = drawerOptions();
    await options.onOpenChange(true);

    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenCalledWith(false);

    runtime.equal = false;
    runtime.confirmClose.mockResolvedValueOnce(false);
    await expect(options.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);
  });
});
