/* eslint-disable vue/one-component-per-file -- Inline stubs keep Drawer lifecycle tests self-contained. */
import type { Component } from 'vue';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DepositCompletion from '../deposit/modules/completion.vue';
import DepositDetail from '../deposit/modules/detail.vue';
import WithdrawalBatch from '../withdrawal/modules/batch.vue';
import WithdrawalDetail from '../withdrawal/modules/detail.vue';
import WithdrawalOperation from '../withdrawal/modules/operation.vue';
import Recipient from '../withdrawal/modules/recipient.vue';
import TransferInitiation from '../withdrawal/modules/transfer-initiation.vue';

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
    approveWithdrawal: vi.fn(),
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

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/views/system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmClose,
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
                : (slots.footer?.() ??
                  h(
                    'button',
                    {
                      'data-test': 'drawer-confirm',
                      onClick: () => options.onConfirm?.(),
                    },
                    'confirm',
                  )),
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
    ElTag: SlotContainer,
  };
});

function drawerOptions() {
  if (!runtime.drawerOptions) throw new Error('Drawer options are missing');
  return runtime.drawerOptions;
}

function mountDrawer(component: Component) {
  return mount(component, {
    global: {
      directives: { access: () => undefined, loading: () => undefined },
    },
  });
}

function button(wrapper: ReturnType<typeof mount>, text: string) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text() === text);
  if (!result) throw new Error(`Missing button: ${text}`);
  return result;
}

function withdrawal(overrides: Record<string, unknown> = {}) {
  return {
    accountHolder: 'Ada Customer',
    accountNumber: '0123456789',
    recipientDialCode: '234',
    recipientPhone: '8098765432',
    bankName: 'Access Bank',
    id: 'WITH-1',
    paymentBankId: 'BANK-1',
    remark: null,
    status: 'APPROVED',
    transactionNo: 'TRANSFER-1',
    ...overrides,
  };
}

describe('customer record Drawer workflows', () => {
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

  it('queries and completes a Deposit inside one Drawer', async () => {
    runtime.drawerData = { principal: '100.00', transactionNo: 'DEP-1' };
    runtime.api.queryAdminDepositOrder.mockResolvedValueOnce({
      originalAmount: '100.00',
      paidAmount: '100.00',
      providerTransactionNo: 'PROVIDER-1',
      queriedAt: '2026-08-20T01:02:03Z',
      status: 'SUCCEEDED',
    });
    const wrapper = mountDrawer(DepositCompletion);
    await drawerOptions().onOpenChange(true);

    await button(wrapper, 'page.rbacCommon.search').trigger('click');
    await flushPromises();

    expect(wrapper.findAll('table')).toHaveLength(1);
    expect(wrapper.text()).toContain(
      'page.finance.collectionOrderStatuses.SUCCEEDED',
    );
    expect(wrapper.text()).toContain('PROVIDER-1');
    await wrapper.findAll('textarea')[1]?.setValue('Admin reason');
    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.queryAdminDepositOrder).toHaveBeenCalledWith('DEP-1');
    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledWith(
      'DEP-1',
      '100.00',
      'Admin reason',
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('validates Deposit completion and keeps a failed submission available for retry', async () => {
    runtime.drawerData = { principal: '100.00', transactionNo: 'DEP-1' };
    const wrapper = mountDrawer(DepositCompletion);
    const options = drawerOptions();
    await options.onOpenChange(true);

    await options.onConfirm();
    expect(runtime.api.completeAdminDeposit).not.toHaveBeenCalled();
    expect(wrapper.get('.finance-record-alert').text()).toContain(
      'page.finance.deposit.completeReasonInvalid',
    );

    await wrapper.findAll('textarea')[1]?.setValue('Admin reason');
    runtime.api.completeAdminDeposit.mockRejectedValueOnce(
      new Error('network'),
    );
    await expect(options.onConfirm()).rejects.toThrow('network');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
  });

  it('loads Deposit transaction data, callback logs, and payload in one Drawer', async () => {
    runtime.drawerData = { transactionNo: 'DEP-1' };
    runtime.api.getAdminDepositDetail.mockResolvedValueOnce({
      paymentTransactionId: 'COLLECTION-ATTEMPT',
    });
    runtime.api.getPaymentTransactionData.mockResolvedValueOnce({
      requestData: 'collection request',
      responseData: 'collection response',
    });
    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-1' }],
      totalCount: 1,
    });
    runtime.api.getProviderCallbackPayload.mockResolvedValueOnce({
      payload: 'callback payload',
    });
    const wrapper = mountDrawer(DepositDetail);
    await drawerOptions().onOpenChange(true);
    await flushPromises();

    await button(
      wrapper,
      'page.finance.paymentTransaction.clickToLoad',
    ).trigger('click');
    await button(
      wrapper,
      'page.finance.paymentTransaction.callbackLogs',
    ).trigger('click');
    await flushPromises();
    await button(wrapper, 'page.finance.paymentTransaction.payload').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.api.getPaymentTransactionData).toHaveBeenCalledWith(
      'COLLECTION-ATTEMPT',
    );
    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'DEP-1',
    });
    expect(wrapper.text()).toContain('callback payload');
  });

  it('continues a batch approval after one business failure and reports every result', async () => {
    runtime.drawerData = {
      operation: 'approve',
      withdrawals: [
        {
          dialCode: '234',
          id: 'WITH-1',
          phone: '8000000001',
          status: 'PENDING',
        },
        {
          dialCode: '234',
          id: 'WITH-2',
          phone: '8000000002',
          status: 'PENDING',
        },
        {
          dialCode: '234',
          id: 'WITH-3',
          phone: '8000000003',
          status: 'PENDING',
        },
      ],
    };
    runtime.api.approveWithdrawal
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('state changed'))
      .mockResolvedValueOnce(undefined);
    runtime.api.getAdminWithdrawalDetail
      .mockResolvedValueOnce({ status: 'APPROVED' })
      .mockResolvedValueOnce({ status: 'REJECTED' })
      .mockResolvedValueOnce({ status: 'APPROVED' });
    const wrapper = mountDrawer(WithdrawalBatch);
    await drawerOptions().onOpenChange(true);

    await button(
      wrapper,
      'page.finance.withdrawal.batch.confirm.approve',
    ).trigger('click');
    await flushPromises();

    expect(runtime.api.approveWithdrawal.mock.calls).toEqual([
      ['WITH-1', false],
      ['WITH-2', false],
      ['WITH-3', false],
    ]);
    const processedRows = wrapper.findAll('.withdrawal-batch__item');
    expect(
      processedRows[0]
        ?.findAll('.withdrawal-batch__statuses > *')
        .map((tag) => tag.text()),
    ).toEqual([
      'page.finance.withdrawalStatuses.PENDING',
      expect.stringContaining(
        'page.finance.withdrawal.batch.succeeded.approve',
      ),
    ]);
    expect(processedRows[1]?.text()).toContain('state changed');
    expect(wrapper.find('.withdrawal-batch__results').exists()).toBe(false);
    expect(wrapper.text()).toContain('state changed');

    expect(wrapper.emitted('complete')).toHaveLength(1);
  });

  it('locks the batch drawer until every selected withdrawal finishes', async () => {
    runtime.drawerData = {
      operation: 'approve',
      withdrawals: [
        {
          dialCode: '234',
          id: 'WITH-1',
          phone: '8000000001',
          status: 'PENDING',
        },
        {
          dialCode: '234',
          id: 'WITH-2',
          phone: '8000000002',
          status: 'PENDING',
        },
      ],
    };
    let finishSecond: (() => void) | undefined;
    runtime.api.approveWithdrawal
      .mockResolvedValueOnce(undefined)
      .mockImplementationOnce(
        () =>
          new Promise<void>((resolve) => {
            finishSecond = resolve;
          }),
      );
    const wrapper = mountDrawer(WithdrawalBatch);
    await drawerOptions().onOpenChange(true);

    await button(
      wrapper,
      'page.finance.withdrawal.batch.confirm.approve',
    ).trigger('click');
    await flushPromises();

    expect(runtime.drawerApi.lock).toHaveBeenCalledOnce();
    expect(drawerOptions().onBeforeClose()).toBe(false);
    expect(
      button(wrapper, 'page.finance.withdrawal.batch.back').attributes(
        'disabled',
      ),
    ).toBeDefined();
    expect(runtime.drawerApi.unlock).not.toHaveBeenCalled();

    finishSecond?.();
    await flushPromises();

    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(drawerOptions().onBeforeClose()).toBe(true);
  });

  it('uses each withdrawal first compatible channel and skips a missing channel', async () => {
    runtime.drawerData = {
      operation: 'transfer',
      withdrawals: [
        {
          dialCode: '234',
          id: 'WITH-1',
          phone: '8000000001',
          status: 'APPROVED',
        },
        {
          dialCode: '234',
          id: 'WITH-2',
          phone: '8000000002',
          status: 'APPROVED',
        },
        {
          dialCode: '234',
          id: 'WITH-3',
          phone: '8000000003',
          status: 'APPROVED',
        },
      ],
    };
    runtime.api.getWithdrawalTransferChannels
      .mockResolvedValueOnce([
        { id: 'CHANNEL-A', provider: 'suppay', title: 'A' },
      ])
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([
        { id: 'CHANNEL-B', provider: 'nekpay', title: 'B' },
        { id: 'CHANNEL-C', provider: 'nekpay', title: 'C' },
      ]);
    const wrapper = mountDrawer(WithdrawalBatch);
    await drawerOptions().onOpenChange(true);
    await flushPromises();

    expect(runtime.api.getWithdrawalTransferChannels.mock.calls).toEqual([
      ['WITH-1', false],
      ['WITH-2', false],
      ['WITH-3', false],
    ]);
    expect(wrapper.text()).toContain('page.finance.withdrawal.batch.noChannel');
    expect(
      button(
        wrapper,
        'page.finance.withdrawal.batch.confirm.transfer',
      ).attributes('disabled'),
    ).toBeUndefined();
    expect(runtime.api.initiateWithdrawalTransfer).not.toHaveBeenCalled();
    await button(
      wrapper,
      'page.finance.withdrawal.batch.confirm.transfer',
    ).trigger('click');
    await flushPromises();
    expect(runtime.api.initiateWithdrawalTransfer.mock.calls).toEqual([
      ['WITH-1', 'CHANNEL-A', false],
      ['WITH-3', 'CHANNEL-B', false],
    ]);
    expect(wrapper.findAll('.withdrawal-batch__item')[1]?.text()).toContain(
      'page.finance.withdrawal.batch.skipped',
    );
  });

  it('submits an empty batch rejection reason as null', async () => {
    runtime.drawerData = {
      operation: 'reject',
      withdrawals: [
        {
          dialCode: '234',
          id: 'WITH-1',
          phone: '8000000001',
          status: 'PENDING',
        },
      ],
    };
    const wrapper = mountDrawer(WithdrawalBatch);
    await drawerOptions().onOpenChange(true);

    await button(
      wrapper,
      'page.finance.withdrawal.batch.confirm.reject',
    ).trigger('click');
    await flushPromises();

    expect(runtime.api.rejectWithdrawal).toHaveBeenCalledWith(
      'WITH-1',
      null,
      false,
    );
  });

  it('keeps Callback payloads isolated when requests finish out of order', async () => {
    runtime.drawerData = { transactionNo: 'DEP-1' };
    runtime.api.getAdminDepositDetail.mockResolvedValueOnce({
      paymentTransactionId: 'COLLECTION-ATTEMPT',
    });
    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-1' }, { id: 'LOG-2' }],
      totalCount: 2,
    });
    let resolveFirst: ((value: { payload: string }) => void) | undefined;
    runtime.api.getProviderCallbackPayload
      .mockImplementationOnce(
        () =>
          new Promise((resolve) => {
            resolveFirst = resolve;
          }),
      )
      .mockResolvedValueOnce({ payload: 'latest payload' });
    const wrapper = mountDrawer(DepositDetail);
    await drawerOptions().onOpenChange(true);
    await button(
      wrapper,
      'page.finance.paymentTransaction.callbackLogs',
    ).trigger('click');
    await flushPromises();
    const payloadButtons = wrapper
      .findAll('button')
      .filter(
        (item) => item.text() === 'page.finance.paymentTransaction.payload',
      );
    if (payloadButtons.length !== 2) throw new Error('Payload actions missing');

    await payloadButtons[0]?.trigger('click');
    await payloadButtons[1]?.trigger('click');
    await flushPromises();
    resolveFirst?.({ payload: 'stale payload' });
    await flushPromises();

    expect(runtime.api.getProviderCallbackPayload.mock.calls).toEqual([
      ['LOG-1'],
      ['LOG-2'],
    ]);
    expect(
      wrapper
        .findAll('.payment-evidence__payload-popover')
        .map((popover) => popover.text()),
    ).toEqual(['stale payload', 'latest payload']);
  });

  it('loads evidence independently for every Withdrawal Transfer Attempt', async () => {
    runtime.drawerData = withdrawal();
    runtime.api.getAdminWithdrawalDetail.mockResolvedValueOnce({
      id: 'WITH-1',
      transactionNo: 'PT-CURRENT',
      transferAttempts: [
        { id: 'ATTEMPT-CURRENT', transactionNo: 'PT-CURRENT' },
        { id: 'ATTEMPT-OLD', transactionNo: 'PT-OLD' },
      ],
    });
    runtime.api.getPaymentTransactionData
      .mockResolvedValueOnce({
        requestData: 'current transfer request',
        responseData: 'current transfer response',
      })
      .mockResolvedValueOnce({
        requestData: 'old transfer request',
        responseData: 'old transfer response',
      });
    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-OLD' }],
      totalCount: 1,
    });
    runtime.api.getProviderCallbackPayload.mockResolvedValueOnce({
      payload: 'old callback payload',
    });
    const wrapper = mountDrawer(WithdrawalDetail);
    await drawerOptions().onOpenChange(true);
    await flushPromises();

    const dataButtons = wrapper
      .findAll('button')
      .filter(
        (item) => item.text() === 'page.finance.paymentTransaction.clickToLoad',
      );
    expect(dataButtons).toHaveLength(2);
    await dataButtons[0]?.trigger('click');
    await dataButtons[1]?.trigger('click');
    await flushPromises();

    const callbackButtons = wrapper
      .findAll('button')
      .filter(
        (item) =>
          item.text() === 'page.finance.paymentTransaction.callbackLogs',
      );
    expect(callbackButtons).toHaveLength(2);
    await callbackButtons[1]?.trigger('click');
    await flushPromises();
    await button(wrapper, 'page.finance.paymentTransaction.payload').trigger(
      'click',
    );
    await flushPromises();

    expect(runtime.api.getPaymentTransactionData.mock.calls).toEqual([
      ['ATTEMPT-CURRENT'],
      ['ATTEMPT-OLD'],
    ]);
    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'PT-OLD',
    });
    expect(wrapper.text()).toContain('current transfer request');
    expect(wrapper.text()).toContain('old transfer response');
    expect(wrapper.text()).toContain('old callback payload');
  });

  it('queries then confirms a Transfer result from the operation Drawer', async () => {
    runtime.drawerData = {
      operation: 'succeeded',
      withdrawal: withdrawal(),
    };
    runtime.api.queryAdminWithdrawalTransferOrder.mockResolvedValueOnce({
      providerTransactionNo: 'PROVIDER-1',
      queriedAt: '2026-08-20T01:02:03Z',
      status: 'SUCCESS',
      transferAmount: '100.00',
    });
    const wrapper = mountDrawer(WithdrawalOperation);
    await drawerOptions().onOpenChange(true);

    await button(wrapper, 'page.finance.withdrawal.queryTransferOrder').trigger(
      'click',
    );
    await wrapper.find('textarea').setValue('Admin verified');
    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.queryAdminWithdrawalTransferOrder).toHaveBeenCalledWith(
      'TRANSFER-1',
    );
    expect(runtime.api.confirmWithdrawalTransferSucceeded).toHaveBeenCalledWith(
      'WITH-1',
      'Admin verified',
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('validates the Transfer operation reason and protects edits on close', async () => {
    runtime.drawerData = {
      operation: 'failed',
      withdrawal: withdrawal(),
    };
    const wrapper = mountDrawer(WithdrawalOperation);
    const options = drawerOptions();
    await options.onOpenChange(true);

    await options.onConfirm();
    expect(runtime.api.confirmWithdrawalTransferFailed).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain(
      'page.finance.withdrawal.operationReasonInvalid',
    );

    await wrapper.find('textarea').setValue('Externally verified');
    await options.onBeforeClose();
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);
  });

  it('submits Transfer initiation directly from one Drawer', async () => {
    runtime.drawerData = withdrawal();
    runtime.api.getWithdrawalTransferChannels.mockResolvedValueOnce([
      {
        id: 'CHANNEL-1',
        provider: 'nekpay',
        providerChannelCode: '520',
        title: 'NekPay',
      },
    ]);
    const wrapper = mountDrawer(TransferInitiation);
    await drawerOptions().onOpenChange(true);
    await flushPromises();
    expect(wrapper.findAll('[data-test="option-group"]')).toHaveLength(0);
    await wrapper.find('[data-test="select-channel"]').trigger('click');
    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.initiateWithdrawalTransfer).toHaveBeenCalledWith(
      'WITH-1',
      'CHANNEL-1',
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('protects a selected Transfer channel on close', async () => {
    runtime.drawerData = withdrawal();
    runtime.api.getWithdrawalTransferChannels.mockResolvedValueOnce([]);
    const wrapper = mountDrawer(TransferInitiation);
    const options = drawerOptions();
    await options.onOpenChange(true);
    await wrapper.find('[data-test="select-channel"]').trigger('click');

    await options.onBeforeClose();
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);
  });

  it('submits recipient changes directly from one Drawer', async () => {
    runtime.drawerData = withdrawal();
    const wrapper = mountDrawer(Recipient);
    await drawerOptions().onOpenChange(true);
    runtime.formValues.reason = 'Bank details verified';

    expect(runtime.formValues.paymentBankId).toBe('BANK-1');

    await wrapper.find('[data-test="drawer-confirm"]').trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalRecipient).toHaveBeenCalledWith(
      'WITH-1',
      {
        accountHolder: 'Ada Customer',
        accountNumber: '0123456789',
        dialCode: '234',
        phone: '8098765432',
        paymentBankId: 'BANK-1',
        reason: 'Bank details verified',
      },
    );
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('protects recipient edits on close', async () => {
    runtime.drawerData = withdrawal();
    mountDrawer(Recipient);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues.reason = 'Bank details verified';

    await options.onBeforeClose();
    expect(runtime.confirmClose).toHaveBeenCalledWith(true);
  });
});
