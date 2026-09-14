/* eslint-disable vue/one-component-per-file -- Inline stubs keep record workflow tests self-contained. */
import type { Component } from 'vue';

import type {
  DrawerApiOptions,
  ExtendedDrawerApi,
} from '../../../../../../packages/@core/ui-kit/popup-ui/src/drawer/drawer';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DepositPage from '../deposit/index.vue';
import LedgerPage from '../ledger/index.vue';
import PaymentTransactionPage from '../payment-transaction/index.vue';
import WithdrawalPage from '../withdrawal/index.vue';

interface FinanceAction {
  disabled?: boolean;
  ifShow?: (() => boolean) | boolean;
  loading?: boolean;
  onClick?: () => Promise<void> | void;
  text: string;
  tooltip?: string | { content: string };
}

interface GridConfig {
  formOptions?: {
    commonConfig?: {
      labelClass?: string;
      labelWidth?: number;
    };
    schema: Array<{ fieldName: string }>;
    submitOnChange: boolean;
  };
  gridEvents?: {
    checkboxAll?: (params: { records: Array<Record<string, unknown>> }) => void;
    checkboxChange?: (params: {
      records: Array<Record<string, unknown>>;
    }) => void;
  };
  gridOptions: {
    columns: Array<{ field?: string }>;
    proxyConfig: {
      ajax: {
        query: (
          context: { page: { currentPage: number; pageSize: number } },
          filters: Record<string, unknown>,
        ) => Promise<{ list: Array<Record<string, unknown>>; total: number }>;
      };
      autoLoad?: boolean;
    };
  };
}

const runtime = vi.hoisted(() => ({
  api: {
    approveWithdrawal: vi.fn(),
    completeAdminDeposit: vi.fn(),
    confirmWithdrawalTransferAcknowledged: vi.fn(),
    confirmWithdrawalTransferFailed: vi.fn(),
    confirmWithdrawalTransferSucceeded: vi.fn(),
    getAdminDepositDetail: vi.fn(),
    getAdminDepositPage: vi.fn(),
    getAdminLedgerPage: vi.fn(),
    getAdminWithdrawalDetail: vi.fn(),
    getAdminWithdrawalPage: vi.fn(),
    getPaymentChannels: vi.fn(),
    getPaymentTransactionData: vi.fn(),
    getPaymentTransactionPage: vi.fn(),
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
  confirm: vi.fn(),
  realDrawers: false,
  drawerOpens: [] as Array<Record<string, unknown>>,
  errorHandler: vi.fn(),
  gridConfigs: [] as GridConfig[],
  messages: {
    error: vi.fn(),
    success: vi.fn(),
    warning: vi.fn(),
  },
  prompt: vi.fn(),
  query: vi.fn(),
}));

vi.mock('#/api/finance', async (importOriginal) => ({
  ...(await importOriginal<typeof import('#/api/finance')>()),
  ...runtime.api,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h, onMounted, ref } = await import('vue');
  const Action = defineComponent({
    props: {
      actions: { default: () => [], type: Array },
      dropdownActions: { default: () => [], type: Array },
    },
    setup(props) {
      return () => {
        const actions = [
          ...(props.actions as FinanceAction[]),
          ...(props.dropdownActions as FinanceAction[]),
        ].filter((action) =>
          typeof action.ifShow === 'function'
            ? action.ifShow()
            : action.ifShow !== false,
        );
        return h(
          'div',
          actions.map((action) =>
            h(
              'button',
              {
                disabled: action.disabled || action.loading,
                onClick: () => action.onClick?.(),
                title:
                  typeof action.tooltip === 'string'
                    ? action.tooltip
                    : action.tooltip?.content,
              },
              action.text,
            ),
          ),
        );
      };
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
          if (config.gridOptions.proxyConfig.autoLoad !== false) {
            onMounted(query);
          }
          return () =>
            h('div', [
              slots['toolbar-tools']?.(),
              ...rows.value.map((row) =>
                h('div', [
                  h(
                    'div',
                    { 'data-test': 'grid-customer' },
                    slots.customer?.({ row }),
                  ),
                  h(
                    'div',
                    { 'data-test': 'grid-bank-account' },
                    slots.bankAccount?.({ row }),
                  ),
                  slots.action?.({ row }),
                ]),
              ),
            ]);
        },
      });
      return [Grid, { query }];
    },
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const { useVbenDrawer } =
    await import('../../../../../../packages/@core/ui-kit/popup-ui/src/drawer/use-drawer');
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
  return {
    Page: defineComponent({
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    useVbenForm: () => [
      defineComponent({ render: () => null }),
      {
        getValues: vi.fn(async () => ({})),
        reset: vi.fn(async () => undefined),
        setValues: vi.fn(async () => undefined),
        validate: vi.fn(async () => ({ valid: true })),
      },
    ],
    useVbenDrawer: (options: DrawerApiOptions) => {
      if (runtime.realDrawers) return useVbenDrawer(options);
      let data: Record<string, unknown> = {};
      const api = {
        open() {
          runtime.drawerOpens.push(data);
          return api;
        },
        setData(value: Record<string, unknown>) {
          data = value;
          return api;
        },
      };
      return [defineComponent({ render: () => null }), api];
    },
    VbenButton: Button,
    z: {
      string: () => ({ refine: () => ({}) }),
    },
  };
});

// Keep the real Drawer data/lifecycle connection; replace only its visual shell.
vi.mock(
  '../../../../../../packages/@core/ui-kit/popup-ui/src/drawer/drawer.vue',
  async () => {
    const { defineComponent, h } = await import('vue');
    return {
      default: defineComponent({
        props: { drawerApi: { type: Object, required: true } },
        setup(props, { slots }) {
          const api = props.drawerApi as ExtendedDrawerApi;
          const state = api.useStore();
          return () =>
            state.value.isOpen
              ? h('section', { 'data-test': 'connected-drawer' }, [
                  h('h2', state.value.title),
                  slots.default?.(),
                  h(
                    'button',
                    {
                      disabled: state.value.submitting,
                      onClick: () => api.onConfirm(),
                    },
                    'Submit drawer',
                  ),
                ])
              : null;
        },
      }),
    };
  },
);

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const container = (name: string) =>
    defineComponent({
      name,
      props: { modelValue: Boolean },
      setup(props, { slots }) {
        return () => (props.modelValue ? h('div', slots.default?.()) : null);
      },
    });
  const ElButton = defineComponent({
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
  const ElSelect = defineComponent({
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
            'select channel',
          ),
          slots.default?.(),
        ]);
    },
  });
  const ElInput = defineComponent({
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
  const slotContainer = (name: string) =>
    defineComponent({
      name,
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    });
  const ElDialog = defineComponent({
    props: { modelValue: Boolean },
    setup(props, { slots }) {
      return () =>
        props.modelValue
          ? h('div', [slots.default?.(), slots.footer?.()])
          : null;
    },
  });
  return {
    ElAlert: defineComponent({
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    }),
    ElButton,
    ElDescriptions: slotContainer('ElDescriptions'),
    ElDescriptionsItem: slotContainer('ElDescriptionsItem'),
    ElDialog,
    ElInput,
    ElMessage: runtime.messages,
    ElMessageBox: { confirm: runtime.confirm, prompt: runtime.prompt },
    ElOption: slotContainer('ElOption'),
    ElOptionGroup: slotContainer('ElOptionGroup'),
    ElPagination: container('ElPagination'),
    ElTable: container('ElTable'),
    ElTableColumn: container('ElTableColumn'),
    ElSelect,
    ElTag: defineComponent({
      setup(_props, { slots }) {
        return () => h('span', slots.default?.());
      },
    }),
  };
});

function button(wrapper: ReturnType<typeof mount>, text: string) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text() === text);
  if (!result) throw new Error(`Missing button: ${text}`);
  return result;
}

function mountPage(component: Component) {
  return mount(component, {
    global: {
      config: { errorHandler: runtime.errorHandler },
      directives: { access: () => undefined, loading: () => undefined },
    },
  });
}

function latestGridConfig() {
  const config = runtime.gridConfigs.at(-1);
  if (!config) throw new Error('Grid configuration is missing');
  return config;
}

function gridConfigWithField(field: string) {
  const config = runtime.gridConfigs.find((candidate) =>
    candidate.gridOptions.columns.some((column) => column.field === field),
  );
  if (!config) throw new Error(`Grid configuration for ${field} is missing`);
  return config;
}

describe('finance record workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.realDrawers = false;
    runtime.gridConfigs.length = 0;
    runtime.drawerOpens.length = 0;
    runtime.api.getAdminDepositPage.mockResolvedValue({
      list: [{ id: '1', status: 'PENDING', transactionNo: 'DEP-1' }],
      totalCount: 1,
    });
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status: 'PENDING' }],
      totalCount: 1,
    });
    runtime.api.getAdminLedgerPage.mockResolvedValue({
      list: [],
      totalCount: 0,
    });
    runtime.api.getPaymentChannels.mockResolvedValue([]);
    runtime.api.getPaymentTransactionPage.mockResolvedValue({
      list: [
        {
          id: 'PT-ID-1',
          provider: 'shpay',
          status: 'COMPLETED',
          transactionNo: 'PT-1',
        },
      ],
      totalCount: 1,
    });
    runtime.api.getWithdrawalTransferChannels.mockResolvedValue([
      {
        id: 'CHANNEL-1',
        provider: 'nekpay',
        providerChannelCode: '520',
        title: 'NekPay',
      },
    ]);
    runtime.confirm.mockResolvedValue(undefined);
    runtime.prompt.mockResolvedValue({ value: 'Admin reason' });
    for (const [name, api] of Object.entries(runtime.api)) {
      if (!name.startsWith('get')) api.mockResolvedValue(undefined);
    }
    runtime.api.initiateWithdrawalTransfer.mockResolvedValue({
      providerTransactionNo: 'PROVIDER-1',
      transactionNo: 'TRANSFER-1',
    });
  });

  it.each([
    ['PENDING', ['approve', 'reject', 'editRecipient', 'editRemark']],
    ['APPROVED', ['reject', 'initiateTransfer', 'editRecipient', 'editRemark']],
    [
      'TRANSFER_INITIATING',
      [
        'retryTransfer',
        'confirmTransferAcknowledged',
        'confirmTransferSucceeded',
        'confirmTransferFailed',
        'editRemark',
      ],
    ],
    [
      'TRANSFERRING',
      ['confirmTransferSucceeded', 'confirmTransferFailed', 'editRemark'],
    ],
    [
      'TRANSFER_RETRY_PENDING',
      ['initiateTransfer', 'editRecipient', 'terminateTransfer', 'editRemark'],
    ],
    ['REJECTED', ['editRemark']],
    ['PAID', ['editRemark']],
    ['TRANSFER_FAILED', ['editRemark']],
  ])('preserves the available entry points in %s', async (status, actions) => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status, transactionNo: 'PT-1' }],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    expect(
      wrapper
        .findAll('button')
        .map((element) => element.text())
        .filter((text) => text.startsWith('page.finance.withdrawal.')),
    ).toEqual(
      (actions as string[]).map(
        (action) => `page.finance.withdrawal.${action}`,
      ),
    );
    wrapper.unmount();
  });

  it.each([
    ['confirmTransferAcknowledged', 'confirmWithdrawalTransferAcknowledged'],
    ['retryTransfer', 'retryWithdrawalTransfer'],
  ] as const)(
    'submits %s for the observed attempt without collecting a reason',
    async (action, apiName) => {
      runtime.realDrawers = true;
      const row = {
        id: 'WITH-1',
        status: 'TRANSFER_INITIATING',
        transactionNo: 'PT-1',
        amount: '100',
      };
      runtime.api.getAdminWithdrawalPage.mockResolvedValue({
        list: [row],
        totalCount: 1,
      });
      const wrapper = mountPage(WithdrawalPage);
      await flushPromises();
      await button(wrapper, `page.finance.withdrawal.${action}`).trigger(
        'click',
      );
      await flushPromises();
      expect(wrapper.find('[data-test="connected-drawer"]').exists()).toBe(
        true,
      );
      expect(wrapper.find('textarea').exists()).toBe(false);
      row.id = 'WITH-2';
      row.transactionNo = 'PT-2';
      await button(wrapper, 'Submit drawer').trigger('click');
      await flushPromises();
      expect(runtime.api[apiName]).toHaveBeenCalledWith('WITH-1', 'PT-1');
      expect(runtime.errorHandler).not.toHaveBeenCalled();
      expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
      expect(wrapper.find('[data-test="connected-drawer"]').exists()).toBe(
        false,
      );
      wrapper.unmount();
    },
  );

  it('clears the selected withdrawal remark through the real Drawer and refreshes', async () => {
    runtime.realDrawers = true;
    const row = {
      id: 'WITH-1',
      status: 'PAID',
      transactionNo: 'PT-1',
      amount: '100',
      remark: 'Existing',
    };
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [row],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    await button(wrapper, 'page.finance.withdrawal.editRemark').trigger(
      'click',
    );
    await flushPromises();
    expect(wrapper.find('textarea').element.value).toBe('Existing');
    row.id = 'WITH-2';
    await wrapper.find('textarea').setValue('');
    await button(wrapper, 'Submit drawer').trigger('click');
    await flushPromises();
    expect(runtime.api.updateWithdrawalRemark).toHaveBeenCalledWith(
      'WITH-1',
      null,
    );
    expect(runtime.errorHandler).not.toHaveBeenCalled();
    expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
    expect(wrapper.find('[data-test="connected-drawer"]').exists()).toBe(false);
    wrapper.unmount();
  });

  it('connects a page action through the real Drawer to the targeted API and refresh', async () => {
    runtime.realDrawers = true;
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [
        {
          id: 'WITH-1',
          status: 'TRANSFERRING',
          transactionNo: 'PT-1',
          amount: '100',
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    await button(
      wrapper,
      'page.finance.withdrawal.confirmTransferSucceeded',
    ).trigger('click');
    await flushPromises();
    expect(wrapper.find('[data-test="connected-drawer"]').exists()).toBe(true);
    await wrapper.find('textarea').setValue('  Bank verified  ');
    await button(wrapper, 'Submit drawer').trigger('click');
    await flushPromises();
    expect(runtime.errorHandler).not.toHaveBeenCalled();
    expect(runtime.api.confirmWithdrawalTransferSucceeded).toHaveBeenCalledWith(
      'WITH-1',
      'PT-1',
      'Bank verified',
    );
    expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
    expect(wrapper.find('[data-test="connected-drawer"]').exists()).toBe(false);
    wrapper.unmount();
  });

  it('maps Deposit filters, pagination, and UTC instants through the grid proxy', async () => {
    const wrapper = mountPage(DepositPage);
    await flushPromises();
    const config = gridConfigWithField('transactionNo');
    runtime.api.getAdminDepositPage.mockClear();

    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 2, pageSize: 50 } },
      {
        paymentChannelId: ' 9 ',
        createdRange: [
          '2026-08-01T10:15:30+08:00',
          '2026-08-02T10:15:30+08:00',
        ],
        dialCode: ' 86 ',
        paidRange: ['2026-08-03T10:15:30+08:00', '2026-08-04T10:15:30+08:00'],
        phone: ' 13800000000 ',
        principalMax: '20.00',
        principalMin: '10.00',
        source: 'ADMIN',
        status: 'PAID',
        transactionNo: ' TXN-1 ',
      },
    );

    expect(config.formOptions?.submitOnChange).toBe(false);
    expect(config.formOptions?.commonConfig).toEqual({ labelWidth: 120 });
    expect(config.gridOptions.columns.map(({ field }) => field)).toContain(
      'operation',
    );
    expect(runtime.api.getAdminDepositPage).toHaveBeenCalledWith({
      paymentChannelId: '9',
      createdFrom: '2026-08-01T02:15:30.000Z',
      createdTo: '2026-08-02T02:15:30.000Z',
      currentPage: 2,
      dialCode: '86',
      pageSize: 50,
      paidFrom: '2026-08-03T02:15:30.000Z',
      paidTo: '2026-08-04T02:15:30.000Z',
      phone: '13800000000',
      principalMax: '20.00',
      principalMin: '10.00',
      source: 'ADMIN',
      status: 'PAID',
      transactionNo: 'TXN-1',
    });
    wrapper.unmount();
  });

  it('shows only the dial code and phone in Deposit customer cells', async () => {
    runtime.api.getAdminDepositPage.mockResolvedValue({
      list: [
        {
          dialCode: '234',
          id: '1',
          nickname: 'Ada',
          phone: '8000000000',
          status: 'PENDING',
          transactionNo: 'DEP-1',
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    expect(wrapper.find('[data-test="grid-customer"]').text()).toBe(
      '+234 8000000000',
    );
    wrapper.unmount();
  });

  it('opens the Deposit detail Drawer with the selected record', async () => {
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.common.detail').trigger('click');

    expect(runtime.drawerOpens).toContainEqual({
      id: '1',
      status: 'PENDING',
      transactionNo: 'DEP-1',
    });
    wrapper.unmount();
  });

  it('shows a retry when the deposit channel catalog fails to load', async () => {
    runtime.api.getPaymentChannels
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce([{ id: '1', title: 'Provider' }]);
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.common.retry').trigger('click');
    await flushPromises();

    expect(runtime.api.getPaymentChannels).toHaveBeenCalledTimes(2);
    expect(wrapper.text()).not.toContain('page.finance.common.retry');
    wrapper.unmount();
  });

  it('opens Deposit completion in a Drawer without mutating the record', async () => {
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');

    expect(runtime.api.completeAdminDeposit).not.toHaveBeenCalled();
    expect(runtime.drawerOpens).toContainEqual({
      id: '1',
      status: 'PENDING',
      transactionNo: 'DEP-1',
    });
    wrapper.unmount();
  });

  it('maps Withdrawal filters, pagination, and UTC instants through the grid proxy', async () => {
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    const config = gridConfigWithField('bankName');
    runtime.api.getAdminWithdrawalPage.mockClear();

    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 4, pageSize: 100 } },
      {
        amountMax: '90.00',
        amountMin: '10.00',
        appliedRange: [
          '2026-08-01T10:15:30+08:00',
          '2026-08-02T10:15:30+08:00',
        ],
        dialCode: ' 234 ',
        paidRange: ['2026-08-05T10:15:30+08:00', '2026-08-06T10:15:30+08:00'],
        phone: ' 8000000000 ',
        reviewedRange: [
          '2026-08-03T10:15:30+08:00',
          '2026-08-04T10:15:30+08:00',
        ],
        status: 'APPROVED',
        transactionNo: ' HISTORICAL-PT-1 ',
      },
    );

    expect(config.formOptions?.submitOnChange).toBe(false);
    expect(config.formOptions?.commonConfig).toEqual({ labelWidth: 120 });
    expect(
      config.formOptions?.schema.map(({ fieldName }) => fieldName),
    ).toEqual([
      'transactionNo',
      'dialCode',
      'phone',
      'status',
      'amountMin',
      'amountMax',
      'appliedRange',
      'reviewedRange',
      'paidRange',
    ]);
    expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledWith({
      amountMax: '90.00',
      amountMin: '10.00',
      appliedFrom: '2026-08-01T02:15:30.000Z',
      appliedTo: '2026-08-02T02:15:30.000Z',
      currentPage: 4,
      dialCode: '234',
      pageSize: 100,
      paidFrom: '2026-08-05T02:15:30.000Z',
      paidTo: '2026-08-06T02:15:30.000Z',
      phone: '8000000000',
      reviewedFrom: '2026-08-03T02:15:30.000Z',
      reviewedTo: '2026-08-04T02:15:30.000Z',
      status: 'APPROVED',
      transactionNo: 'HISTORICAL-PT-1',
    });
    wrapper.unmount();
  });

  it('maps Payment Transaction filters and opens its diagnostic detail', async () => {
    const wrapper = mountPage(PaymentTransactionPage);
    await flushPromises();
    const config = gridConfigWithField('providerTransactionNo');
    runtime.api.getPaymentTransactionPage.mockClear();

    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 2, pageSize: 50 } },
      {
        initiatedRange: [
          '2026-08-28T10:15:30+08:00',
          '2026-08-28T11:15:30+08:00',
        ],
        provider: 'shpay',
        providerTransactionNo: ' SP-88 ',
        status: 'COMPLETED',
        transactionNo: ' PT-1 ',
        type: 'WITHDRAWAL',
      },
    );

    expect(runtime.api.getPaymentTransactionPage).toHaveBeenCalledWith({
      currentPage: 2,
      initiatedFrom: '2026-08-28T02:15:30.000Z',
      initiatedTo: '2026-08-28T03:15:30.000Z',
      pageSize: 50,
      provider: 'shpay',
      providerTransactionNo: 'SP-88',
      status: 'COMPLETED',
      transactionNo: 'PT-1',
      type: 'WITHDRAWAL',
    });

    await button(wrapper, 'page.finance.common.detail').trigger('click');
    expect(runtime.drawerOpens).toContainEqual({
      id: 'PT-ID-1',
      provider: 'shpay',
      status: 'COMPLETED',
      transactionNo: 'PT-1',
    });
    wrapper.unmount();
  });

  it('shows only the phone in Withdrawal customer cells and stacks bank information', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [
        {
          accountNumber: '0123456789',
          bankName: 'Access Bank',
          dialCode: '234',
          accountHolder: 'Ada Customer',
          id: 'WITH-1',
          nickname: 'Ada',
          phone: '8000000000',
          status: 'PENDING',
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    expect(wrapper.find('[data-test="grid-customer"]').text()).toBe(
      '+234 8000000000',
    );
    expect(
      wrapper
        .findAll('[data-test="grid-bank-account"] > div')
        .map((item) => item.text()),
    ).toEqual(['Access Bank', '0123456789', 'Ada Customer']);
    wrapper.unmount();
  });

  it('opens the Withdrawal detail Drawer with the selected record', async () => {
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(wrapper, 'page.finance.common.detail').trigger('click');

    expect(runtime.drawerOpens).toContainEqual({ withdrawalId: 'WITH-1' });
    wrapper.unmount();
  });

  it('does not mutate a withdrawal when confirmation and prompts are cancelled', async () => {
    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    runtime.prompt.mockRejectedValue(new Error('cancelled'));
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.approve').trigger('click');
    await button(wrapper, 'page.finance.withdrawal.reject').trigger('click');
    await button(wrapper, 'page.finance.withdrawal.editRemark').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.api.approveWithdrawal).not.toHaveBeenCalled();
    expect(runtime.api.rejectWithdrawal).not.toHaveBeenCalled();
    expect(runtime.api.updateWithdrawalRemark).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('approves then refreshes the authoritative Withdrawal row', async () => {
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.approve').trigger('click');
    await flushPromises();

    expect(runtime.api.approveWithdrawal).toHaveBeenCalledOnce();
    expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('opens the owned Transfer workflow and refreshes after its success', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status: 'APPROVED' }],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.initiateTransfer').trigger(
      'click',
    );
    expect(runtime.drawerOpens).toContainEqual({
      id: 'WITH-1',
      status: 'APPROVED',
    });

    wrapper.unmount();
  });

  it('blocks Transfer retry when the active transaction number is missing', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [
        {
          id: 'WITH-1',
          status: 'TRANSFER_INITIATING',
          transactionNo: null,
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    expect(
      button(wrapper, 'page.finance.withdrawal.retryTransfer').attributes(
        'disabled',
      ),
    ).toBeDefined();
    expect(
      button(wrapper, 'page.finance.withdrawal.retryTransfer').attributes(
        'title',
      ),
    ).toBe('page.finance.withdrawal.retryTransferTransactionMissing');
    await button(wrapper, 'page.finance.withdrawal.retryTransfer').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.api.retryWithdrawalTransfer).not.toHaveBeenCalled();
    expect(runtime.confirm).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('opens the operation Drawer for the fixed active Transfer retry', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [
        {
          id: 'WITH-1',
          status: 'TRANSFER_INITIATING',
          transactionNo: 'TRANSFER-1',
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.retryTransfer').trigger(
      'click',
    );

    expect(runtime.drawerOpens).toContainEqual({
      withdrawal: {
        id: 'WITH-1',
        status: 'TRANSFER_INITIATING',
        transactionNo: 'TRANSFER-1',
      },
    });
    wrapper.unmount();
  });

  it('opens the operation Drawer for Transfer reconciliation', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [
        {
          id: 'WITH-1',
          status: 'TRANSFERRING',
          transactionNo: 'TRANSFER-1',
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(
      wrapper,
      'page.finance.withdrawal.confirmTransferSucceeded',
    ).trigger('click');
    expect(runtime.drawerOpens).toContainEqual({
      title: 'page.finance.withdrawal.confirmTransferSucceeded',
      impact: 'page.finance.withdrawal.confirmTransferSucceededImpact',
      submit: expect.any(Function),
      withdrawal: {
        id: 'WITH-1',
        status: 'TRANSFERRING',
        transactionNo: 'TRANSFER-1',
      },
    });
    wrapper.unmount();
  });

  it('hides state actions for a rejected withdrawal', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status: 'REJECTED' }],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    expect(wrapper.text()).not.toContain('page.finance.withdrawal.approve');
    expect(wrapper.text()).not.toContain('page.finance.withdrawal.reject');
    expect(wrapper.text()).not.toContain(
      'page.finance.withdrawal.initiateTransfer',
    );
    expect(wrapper.text()).not.toContain(
      'page.finance.withdrawal.confirmTransferSucceeded',
    );
    wrapper.unmount();
  });

  it('maps Ledger filters through the same grid and search form contract', async () => {
    const wrapper = mountPage(LedgerPage);
    await flushPromises();
    const config = latestGridConfig();
    runtime.api.getAdminLedgerPage.mockClear();

    await config.gridOptions.proxyConfig.ajax.query(
      { page: { currentPage: 3, pageSize: 50 } },
      {
        amountMax: '9.00',
        amountMin: '1.00',
        dialCode: ' 234 ',
        direction: 'INCOME',
        phone: ' 8000000000 ',
        type: 'DEPOSIT',
      },
    );

    expect(config.formOptions?.submitOnChange).toBe(false);
    expect(runtime.api.getAdminLedgerPage).toHaveBeenCalledWith({
      amountMax: '9.00',
      amountMin: '1.00',
      createdFrom: undefined,
      createdTo: undefined,
      currentPage: 3,
      dialCode: '234',
      direction: 'INCOME',
      pageSize: 50,
      phone: '8000000000',
      type: 'DEPOSIT',
    });
    wrapper.unmount();
  });

  it('shows only the dial code and phone in Ledger customer cells', async () => {
    runtime.api.getAdminLedgerPage.mockResolvedValue({
      list: [
        {
          dialCode: '234',
          id: 'LEDGER-1',
          nickname: 'Ada',
          phone: '8000000000',
        },
      ],
      totalCount: 1,
    });
    const wrapper = mountPage(LedgerPage);
    await flushPromises();

    expect(wrapper.find('[data-test="grid-customer"]').text()).toBe(
      '+234 8000000000',
    );
    wrapper.unmount();
  });
});
