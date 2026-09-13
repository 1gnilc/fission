/* eslint-disable vue/one-component-per-file -- Behavioral test fixtures for the shared UI adapters. */
import type { Component } from 'vue';

import type { WithdrawalApi } from '#/api/finance';

import { mount } from '@vue/test-utils';

import { afterEach, beforeEach, vi } from 'vitest';

interface GridConfig {
  gridOptions: {
    proxyConfig: {
      ajax: {
        query: (context: {
          page: { currentPage: number; pageSize: number };
        }) => Promise<{ list: Array<Record<string, unknown>>; total: number }>;
      };
    };
  };
}

const runtime = vi.hoisted(() => ({
  api: {
    completeAdminDeposit: vi.fn(),
    confirmWithdrawalTransferAcknowledged: vi.fn(),
    confirmWithdrawalTransferFailed: vi.fn(),
    confirmWithdrawalTransferSucceeded: vi.fn(),
    getAdminDepositDetail: vi.fn(),
    getAdminWithdrawalDetail: vi.fn(),
    getPaymentBanks: vi.fn(),
    getPaymentTransactionData: vi.fn(),
    getProviderCallbackLogPage: vi.fn(),
    getProviderCallbackPayload: vi.fn(),
    getWithdrawalTransferChannels: vi.fn(),
    initiateWithdrawalTransfer: vi.fn(),
    queryAdminDepositOrder: vi.fn(),
    queryAdminWithdrawalTransferOrder: vi.fn(),
    rejectWithdrawal: vi.fn(),
    retryWithdrawalTransfer: vi.fn(),
    terminateWithdrawalTransfer: vi.fn(),
    updateWithdrawalRecipient: vi.fn(),
    updateWithdrawalRemark: vi.fn(),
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
  drawerOptions: undefined as Record<string, any> | undefined,
  formApi: {
    getValues: vi.fn(),
    reset: vi.fn(),
    setValues: vi.fn(),
    updateSchema: vi.fn(),
    validate: vi.fn(),
  },
  formValues: {} as Record<string, string>,
  gridConfig: undefined as GridConfig | undefined,
  messages: { success: vi.fn() },
}));

vi.mock('#/api/finance', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));
vi.mock('@vben/utils', () => ({
  isEqual: (left: unknown, right: unknown) =>
    JSON.stringify(left) === JSON.stringify(right),
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const rule = { refine: () => rule };
  return {
    useVbenForm: () => [
      defineComponent({ render: () => null }),
      runtime.formApi,
    ],
    z: { string: () => rule },
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    useVbenDrawer: (options: Record<string, any>) => {
      runtime.drawerOptions = options;
      const Drawer = defineComponent({
        setup(_props, { slots }) {
          return () =>
            h('section', [
              slots.default?.(),
              options.footer === false
                ? null
                : h(
                    'button',
                    {
                      'data-test': 'drawer-confirm',
                      onClick: () => options.onConfirm?.(),
                    },
                    'confirm',
                  ),
            ]);
        },
      });
      return [Drawer, runtime.drawerApi];
    },
  };
});

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h, ref } = await import('vue');
  const Action = defineComponent({
    props: { actions: { default: () => [], type: Array } },
    setup(props) {
      return () =>
        h(
          'div',
          (props.actions as Array<{ onClick: () => void; text: string }>).map(
            (action) => h('button', { onClick: action.onClick }, action.text),
          ),
        );
    },
  });
  return {
    VbenTableAction: Action,
    useVbenVxeGrid: (config: GridConfig) => {
      runtime.gridConfig = config;
      const rows = ref<Array<Record<string, unknown>>>([]);
      const query = vi.fn(async () => {
        const result = await config.gridOptions.proxyConfig.ajax.query({
          page: { currentPage: 1, pageSize: 20 },
        });
        rows.value = result.list;
      });
      const Grid = defineComponent({
        setup(_props, { slots }) {
          return () =>
            h(
              'div',
              rows.value.map((row) => slots.messageAndAction?.({ row })),
            );
        },
      });
      return [
        Grid,
        {
          grid: {
            loadData: vi.fn(async (data: Array<Record<string, unknown>>) => {
              rows.value = data;
            }),
          },
          query,
        },
      ];
    },
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const SlotContainer = defineComponent({
    props: {
      label: { default: undefined, type: String },
      title: { default: undefined, type: String },
    },
    setup(props, { slots }) {
      return () => h('div', [props.title, props.label, slots.default?.()]);
    },
  });
  const Descriptions = defineComponent({
    setup(_props, { slots }) {
      return () => h('table', [h('tbody', slots.default?.())]);
    },
  });
  const DescriptionsItem = defineComponent({
    props: { label: { default: undefined, type: String } },
    setup(props, { slots }) {
      return () => h('tr', [h('th', props.label), h('td', slots.default?.())]);
    },
  });
  const Button = defineComponent({
    props: { disabled: Boolean, loading: Boolean },
    emits: ['click'],
    setup(props, { emit, slots }) {
      return () =>
        h(
          'button',
          {
            disabled: props.disabled || props.loading,
            onClick: () => emit('click'),
          },
          slots.default?.(),
        );
    },
  });
  const Popover = defineComponent({
    props: { trigger: { default: '', type: String } },
    emits: ['show'],
    setup(props, { emit, slots }) {
      return () =>
        h(
          'div',
          {
            'data-popover-trigger': props.trigger,
            onClick: () => emit('show'),
          },
          [slots.reference?.(), slots.default?.()],
        );
    },
  });
  const Input = defineComponent({
    props: { modelValue: { default: '', type: String } },
    emits: ['update:modelValue'],
    setup(props, { emit }) {
      return () =>
        h('textarea', {
          onInput: (event: Event) =>
            emit(
              'update:modelValue',
              (event.target as HTMLTextAreaElement).value,
            ),
          value: props.modelValue,
        });
    },
  });
  const Select = defineComponent({
    emits: ['update:modelValue'],
    setup(_props, { emit, slots }) {
      return () =>
        h('div', [
          h(
            'button',
            {
              'data-test': 'select-channel',
              onClick: () => emit('update:modelValue', 'CHANNEL-1'),
            },
            'select',
          ),
          slots.default?.(),
        ]);
    },
  });
  const OptionGroup = defineComponent({
    props: { label: { default: undefined, type: String } },
    setup(props, { slots }) {
      return () =>
        h('div', { 'data-test': 'option-group' }, [
          props.label,
          slots.default?.(),
        ]);
    },
  });
  return {
    ElAlert: SlotContainer,
    ElButton: Button,
    ElDescriptions: Descriptions,
    ElDescriptionsItem: DescriptionsItem,
    ElInput: Input,
    ElMessage: runtime.messages,
    ElOption: SlotContainer,
    ElOptionGroup: OptionGroup,
    ElPopover: Popover,
    ElSelect: Select,
  };
});

export function drawerOptions() {
  if (!runtime.drawerOptions) throw new Error('Drawer options are missing');
  return runtime.drawerOptions;
}

const mounted: ReturnType<typeof mount>[] = [];
afterEach(() => {
  for (const wrapper of mounted.splice(0)) wrapper.unmount();
});

export function mountDrawer(component: Component) {
  const wrapper = mount(component, {
    global: {
      directives: { access: () => undefined, loading: () => undefined },
    },
  });
  mounted.push(wrapper);
  return wrapper;
}

export function button(wrapper: ReturnType<typeof mount>, text: string) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text() === text);
  if (!result) throw new Error(`Missing button: ${text}`);
  return result;
}

export function withdrawal(
  overrides: Partial<WithdrawalApi.WithdrawalRecord> = {},
) {
  return {
    accountHolder: 'Ada Customer',
    accountNumber: '0123456789',
    bankName: 'Access Bank',
    id: 'WITH-1',
    paymentBankId: 'BANK-1',
    remark: null,
    status: 'APPROVED',
    transactionNo: 'TRANSFER-1',
    amount: '100.00',
    fee: '0.00',
    netAmount: '100.00',
    createTime: '2026-08-20T00:00:00Z',
    customerId: 'C-1',
    dialCode: '234',
    phone: '8000000000',
    nickname: 'Ada',
    errorMsg: null,
    paidTime: null,
    paymentChannelId: null,
    channelTitle: null,
    provider: null,
    providerChannelCode: null,
    rejectionReason: null,
    reviewTime: null,
    terminationReason: null,
    ...overrides,
  } satisfies WithdrawalApi.WithdrawalRecord;
}

vi.mock('@vben/icons', () => ({ IconifyIcon: { render: () => null } }));
beforeEach(() => {
  vi.clearAllMocks();
  runtime.drawerOptions = undefined;
  runtime.drawerData = {};
  runtime.drawerApi.getData.mockImplementation(() => runtime.drawerData);
  runtime.drawerApi.close.mockResolvedValue(undefined);
  runtime.confirmClose.mockResolvedValue(true);
  runtime.formValues = {};
  runtime.formApi.getValues.mockImplementation(async () => ({
    ...runtime.formValues,
  }));
  runtime.formApi.reset.mockResolvedValue(undefined);
  runtime.formApi.updateSchema.mockResolvedValue(undefined);
  runtime.formApi.setValues.mockImplementation(async (values) => {
    runtime.formValues = { ...values };
  });
  runtime.formApi.validate.mockResolvedValue({ valid: true });
  for (const api of Object.values(runtime.api))
    api.mockResolvedValue(undefined);
  runtime.api.getPaymentBanks.mockResolvedValue([
    {
      enabled: true,
      id: 'BANK-1',
      name: 'Access Bank',
      providerBankCodes: [{ bankCode: 'NGR044', provider: 'nekpay' }],
      symbol: 'ACCESSBANK',
    },
  ]);
});

export { runtime };
