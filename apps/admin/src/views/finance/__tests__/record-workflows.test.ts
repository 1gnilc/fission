/* eslint-disable vue/one-component-per-file -- Inline stubs keep record workflow tests self-contained. */
import type { Component } from 'vue';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DepositPage from '../deposit/index.vue';
import LedgerPage from '../ledger/index.vue';
import WithdrawalPage from '../withdrawal/index.vue';

interface FinanceAction {
  disabled?: boolean;
  ifShow?: (() => boolean) | boolean;
  loading?: boolean;
  onClick?: () => Promise<void> | void;
  text: string;
}

interface GridConfig {
  formOptions?: {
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
    confirmWithdrawalTransferFailed: vi.fn(),
    confirmWithdrawalTransferSucceeded: vi.fn(),
    getAdminDepositDetail: vi.fn(),
    getAdminDepositPage: vi.fn(),
    getAdminLedgerPage: vi.fn(),
    getAdminWithdrawalDetail: vi.fn(),
    getAdminWithdrawalPage: vi.fn(),
    getPaymentChannels: vi.fn(),
    getProviderCallbackLogPage: vi.fn(),
    getProviderCallbackPayload: vi.fn(),
    initiateWithdrawalTransfer: vi.fn(),
    rejectWithdrawal: vi.fn(),
    updateWithdrawalRemark: vi.fn(),
  },
  financeApi: {
    DepositSources: ['PROVIDER', 'ADMIN'],
    DepositStatuses: ['PENDING', 'PAID', 'CANCELLED'],
    LedgerDirections: ['INCOME', 'EXPENSE'],
    LedgerTypes: [
      'COMPANY_REWARD',
      'DEPOSIT',
      'DEPOSIT_GIFT',
      'WITHDRAWAL_HOLD',
      'WITHDRAWAL_RELEASE',
      'PENALTY',
      'REGISTRATION_GIFT',
      'WORK_EARNING',
      'REFERRAL_LEVEL_REWARD',
      'REFERRAL_TIER_REWARD',
    ],
    WithdrawalStatuses: [
      'PENDING',
      'APPROVED',
      'TRANSFERRING',
      'REJECTED',
      'PAID',
      'TRANSFER_FAILED',
    ],
  },
  confirm: vi.fn(),
  errorHandler: vi.fn(),
  gridConfigs: [] as GridConfig[],
  prompt: vi.fn(),
  query: vi.fn(),
}));

vi.mock('#/api', () => ({ ...runtime.api, FinanceApi: runtime.financeApi }));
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
    VbenButton: Button,
  };
});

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
  return {
    ElAlert: defineComponent({
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    }),
    ElButton,
    ElDescriptions: container('ElDescriptions'),
    ElDescriptionsItem: container('ElDescriptionsItem'),
    ElDialog: container('ElDialog'),
    ElMessage: { success: vi.fn(), warning: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm, prompt: runtime.prompt },
    ElPagination: container('ElPagination'),
    ElTable: container('ElTable'),
    ElTableColumn: container('ElTableColumn'),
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
    runtime.gridConfigs.length = 0;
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
    runtime.confirm.mockResolvedValue(undefined);
    runtime.prompt.mockResolvedValue({ value: 'Admin reason' });
    for (const [name, api] of Object.entries(runtime.api)) {
      if (!name.startsWith('get')) api.mockResolvedValue(undefined);
    }
    runtime.api.initiateWithdrawalTransfer.mockResolvedValue({
      status: 'ACCEPTED',
      transactionNo: 'TRANSFER-1',
    });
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

  it('does not complete a deposit when the reason prompt is cancelled', async () => {
    runtime.prompt.mockRejectedValueOnce(new Error('cancelled'));
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();

    expect(runtime.api.completeAdminDeposit).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('completes a pending deposit and refreshes authoritative grid data', async () => {
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();

    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledWith(
      'DEP-1',
      'Admin reason',
    );
    expect(runtime.api.getAdminDepositPage).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('loads callback logs through a paginated nested grid', async () => {
    runtime.api.getProviderCallbackLogPage.mockResolvedValue({
      list: [{ id: 'LOG-1', result: 'APPLIED' }],
      totalCount: 1,
    });
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.callbackLogs').trigger('click');
    await flushPromises();

    const config = gridConfigWithField('httpStatus');
    expect(config.gridOptions.columns.map(({ field }) => field)).toEqual([
      'createTime',
      'result',
      'httpStatus',
      'clientIp',
      'message',
      'operation',
    ]);
    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'DEP-1',
    });
    wrapper.unmount();
  });

  it('keeps a failed deposit completion unlocked for retry', async () => {
    runtime.api.completeAdminDeposit
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(undefined);
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();
    expect(
      button(wrapper, 'page.finance.deposit.complete').attributes('disabled'),
    ).toBeUndefined();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();
    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledTimes(2);
    expect(runtime.api.getAdminDepositPage).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('maps Withdrawal filters, pagination, and UTC instants through the grid proxy', async () => {
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    const config = gridConfigWithField('bankCode');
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
      },
    );

    expect(config.formOptions?.submitOnChange).toBe(false);
    expect(
      config.formOptions?.schema.map(({ fieldName }) => fieldName),
    ).toEqual([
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

  it.each([
    {
      api: 'approveWithdrawal' as const,
      button: 'page.finance.withdrawal.approve',
      status: 'PENDING',
    },
    {
      api: 'rejectWithdrawal' as const,
      button: 'page.finance.withdrawal.reject',
      status: 'PENDING',
    },
    {
      api: 'initiateWithdrawalTransfer' as const,
      button: 'page.finance.withdrawal.initiateTransfer',
      status: 'APPROVED',
    },
    {
      api: 'updateWithdrawalRemark' as const,
      button: 'page.finance.withdrawal.editRemark',
      status: 'PENDING',
    },
  ])(
    'runs $api then refreshes the authoritative grid row',
    async ({ api, button: label, status }) => {
      runtime.api.getAdminWithdrawalPage.mockResolvedValue({
        list: [{ id: 'WITH-1', status }],
        totalCount: 1,
      });
      const wrapper = mountPage(WithdrawalPage);
      await flushPromises();

      await button(wrapper, label).trigger('click');
      await flushPromises();

      expect(runtime.api[api]).toHaveBeenCalledOnce();
      expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
      wrapper.unmount();
    },
  );

  it('describes the non-retryable effect before initiating a Transfer', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status: 'APPROVED' }],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.initiateTransfer').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.confirm).toHaveBeenCalledWith(
      'page.finance.withdrawal.initiateTransferImpact',
      'page.finance.withdrawal.initiateTransfer',
      { type: 'warning' },
    );
    wrapper.unmount();
  });

  it.each([
    {
      api: 'confirmWithdrawalTransferSucceeded' as const,
      button: 'page.finance.withdrawal.confirmTransferSucceeded',
    },
    {
      api: 'confirmWithdrawalTransferFailed' as const,
      button: 'page.finance.withdrawal.confirmTransferFailed',
    },
  ])(
    'reconciles one transferring withdrawal through $api',
    async ({ api, button: label }) => {
      runtime.api.getAdminWithdrawalPage.mockResolvedValue({
        list: [{ id: 'WITH-1', status: 'TRANSFERRING' }],
        totalCount: 1,
      });
      const wrapper = mountPage(WithdrawalPage);
      await flushPromises();

      await button(wrapper, label).trigger('click');
      await flushPromises();

      expect(runtime.api[api]).toHaveBeenCalledWith('WITH-1', 'Admin reason');
      expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
      expect(runtime.prompt).toHaveBeenCalledWith(
        api === 'confirmWithdrawalTransferSucceeded'
          ? 'page.finance.withdrawal.confirmTransferSucceededImpact'
          : 'page.finance.withdrawal.confirmTransferFailedImpact',
        label,
        expect.objectContaining({ type: 'warning' }),
      );
      wrapper.unmount();
    },
  );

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
