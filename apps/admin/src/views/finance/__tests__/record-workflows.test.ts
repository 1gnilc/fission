/* eslint-disable vue/one-component-per-file -- Inline stubs keep record workflow tests self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DepositPage from '../deposit/index.vue';
import WithdrawalPage from '../withdrawal/index.vue';

const runtime = vi.hoisted(() => ({
  api: {
    approveWithdrawal: vi.fn(),
    completeAdminDeposit: vi.fn(),
    getAdminDepositDetail: vi.fn(),
    getAdminDepositPage: vi.fn(),
    getAdminWithdrawalDetail: vi.fn(),
    getAdminWithdrawalPage: vi.fn(),
    getCallbackLogPage: vi.fn(),
    getCallbackPayload: vi.fn(),
    getDepositChannels: vi.fn(),
    markWithdrawalPaid: vi.fn(),
    markWithdrawalsPaid: vi.fn(),
    rejectWithdrawal: vi.fn(),
    updateWithdrawalRemark: vi.fn(),
  },
  confirm: vi.fn(),
  errorHandler: vi.fn(),
  prompt: vi.fn(),
  tableRowsKey: Symbol('tableRows'),
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/utils', () => ({ formatDateTime: (value: string) => value }));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    Page: defineComponent({
      name: 'FinanceRecordPageStub',
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h, inject, provide, toRef } = await import('vue');
  const container = (name: string) =>
    defineComponent({
      name,
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    });
  const ElButton = defineComponent({
    name: 'ElButton',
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
  const ElTable = defineComponent({
    name: 'ElTable',
    props: { data: { default: () => [], type: Array } },
    emits: ['selection-change'],
    setup(props, { slots }) {
      provide(runtime.tableRowsKey, toRef(props, 'data'));
      return () => h('div', slots.default?.());
    },
  });
  const ElTableColumn = defineComponent({
    name: 'ElTableColumn',
    props: { prop: { default: '', type: String } },
    setup(props, { slots }) {
      const rows = inject<{ value: Array<Record<string, unknown>> }>(
        runtime.tableRowsKey,
        { value: [] },
      );
      return () =>
        h(
          'div',
          rows.value.map((row) =>
            slots.default
              ? slots.default({ row })
              : h('span', String(props.prop ? row[props.prop] : '')),
          ),
        );
    },
  });
  return {
    ElAlert: container('ElAlert'),
    ElButton,
    ElDatePicker: container('ElDatePicker'),
    ElDescriptions: container('ElDescriptions'),
    ElDescriptionsItem: container('ElDescriptionsItem'),
    ElDialog: container('ElDialog'),
    ElForm: container('ElForm'),
    ElFormItem: container('ElFormItem'),
    ElInput: container('ElInput'),
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm, prompt: runtime.prompt },
    ElOption: container('ElOption'),
    ElPagination: container('ElPagination'),
    ElSelect: container('ElSelect'),
    ElTable,
    ElTableColumn,
    ElTag: container('ElTag'),
  };
});

function button(wrapper: ReturnType<typeof mount>, text: string) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text() === text);
  if (!result) throw new Error(`Missing button: ${text}`);
  return result;
}

function mountPage(component: typeof DepositPage | typeof WithdrawalPage) {
  return mount(component, {
    global: {
      config: { errorHandler: runtime.errorHandler },
      directives: { access: () => undefined, loading: () => undefined },
    },
  });
}

describe('finance record workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.api.getAdminDepositPage.mockResolvedValue({
      list: [{ status: 'PENDING', txnId: 'DEP-1' }],
      totalCount: 1,
    });
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status: 'PENDING' }],
      totalCount: 1,
    });
    runtime.api.getDepositChannels.mockResolvedValue([]);
    runtime.confirm.mockResolvedValue(undefined);
    runtime.prompt.mockResolvedValue({ value: 'Admin reason' });
  });

  it('shows a retry when the deposit channel catalog fails to load', async () => {
    runtime.api.getDepositChannels
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce([{ id: '1', title: 'Provider' }]);
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.common.retry').trigger('click');
    await flushPromises();

    expect(runtime.api.getDepositChannels).toHaveBeenCalledTimes(2);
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

  it('completes a pending deposit once and reloads its authoritative state', async () => {
    runtime.api.getAdminDepositPage
      .mockResolvedValueOnce({
        list: [{ status: 'PENDING', txnId: 'DEP-1' }],
        totalCount: 1,
      })
      .mockResolvedValueOnce({
        list: [{ status: 'PAID', txnId: 'DEP-1' }],
        totalCount: 1,
      });
    runtime.api.completeAdminDeposit.mockResolvedValue(undefined);
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();

    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledWith(
      'DEP-1',
      'Admin reason',
    );
    expect(runtime.api.getAdminDepositPage).toHaveBeenCalledTimes(2);
    expect(wrapper.text()).not.toContain('page.finance.deposit.complete');
    wrapper.unmount();
  });

  it('keeps a failed deposit actionable and unlocks it for retry', async () => {
    runtime.api.completeAdminDeposit
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(undefined);
    const wrapper = mountPage(DepositPage);
    await flushPromises();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();
    expect(runtime.api.getAdminDepositPage).toHaveBeenCalledOnce();
    expect(
      button(wrapper, 'page.finance.deposit.complete').attributes('disabled'),
    ).toBeUndefined();

    await button(wrapper, 'page.finance.deposit.complete').trigger('click');
    await flushPromises();
    expect(runtime.api.completeAdminDeposit).toHaveBeenCalledTimes(2);
    expect(runtime.api.getAdminDepositPage).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('does not mutate a withdrawal when confirmation or prompts are cancelled', async () => {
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
      result: 'APPROVED',
      status: 'PENDING',
    },
    {
      api: 'rejectWithdrawal' as const,
      button: 'page.finance.withdrawal.reject',
      result: 'REJECTED',
      status: 'PENDING',
    },
    {
      api: 'markWithdrawalPaid' as const,
      button: 'page.finance.withdrawal.paid',
      result: 'PAID',
      status: 'APPROVED',
    },
    {
      api: 'updateWithdrawalRemark' as const,
      button: 'page.finance.withdrawal.editRemark',
      result: 'PENDING',
      status: 'PENDING',
    },
  ])(
    'runs $api only after confirmation and reloads the authoritative row',
    async ({ api, button: label, result, status }) => {
      runtime.api.getAdminWithdrawalPage
        .mockResolvedValueOnce({
          list: [{ id: 'WITH-1', status }],
          totalCount: 1,
        })
        .mockResolvedValueOnce({
          list: [{ id: 'WITH-1', status: result }],
          totalCount: 1,
        });
      runtime.api[api].mockResolvedValue(undefined);
      const wrapper = mountPage(WithdrawalPage);
      await flushPromises();

      await button(wrapper, label).trigger('click');
      await flushPromises();

      expect(runtime.api[api]).toHaveBeenCalledOnce();
      expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
      wrapper.unmount();
    },
  );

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
      api: 'markWithdrawalPaid' as const,
      button: 'page.finance.withdrawal.paid',
      status: 'APPROVED',
    },
    {
      api: 'updateWithdrawalRemark' as const,
      button: 'page.finance.withdrawal.editRemark',
      status: 'PENDING',
    },
  ])(
    'keeps $api actionable after a request failure',
    async ({ api, button: label, status }) => {
      runtime.api.getAdminWithdrawalPage.mockResolvedValue({
        list: [{ id: 'WITH-1', status }],
        totalCount: 1,
      });
      runtime.api[api].mockRejectedValueOnce(new Error('network'));
      const wrapper = mountPage(WithdrawalPage);
      await flushPromises();

      await button(wrapper, label).trigger('click');
      await flushPromises();

      expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledOnce();
      expect(button(wrapper, label).attributes('disabled')).toBeUndefined();
      wrapper.unmount();
    },
  );

  it('batch-marks only selected approved withdrawals and reloads them', async () => {
    const approved = { id: 'WITH-1', status: 'APPROVED' };
    runtime.api.getAdminWithdrawalPage
      .mockResolvedValueOnce({ list: [approved], totalCount: 1 })
      .mockResolvedValueOnce({
        list: [{ ...approved, status: 'PAID' }],
        totalCount: 1,
      });
    runtime.api.markWithdrawalsPaid.mockResolvedValue(undefined);
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    wrapper
      .findComponent({ name: 'ElTable' })
      .vm.$emit('selection-change', [approved]);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.batchPaid').trigger('click');
    await flushPromises();

    expect(runtime.api.markWithdrawalsPaid).toHaveBeenCalledWith(['WITH-1']);
    expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('keeps batch paid unlocked after a request failure', async () => {
    const approved = { id: 'WITH-1', status: 'APPROVED' };
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [approved],
      totalCount: 1,
    });
    runtime.api.markWithdrawalsPaid.mockRejectedValueOnce(new Error('network'));
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();
    wrapper
      .findComponent({ name: 'ElTable' })
      .vm.$emit('selection-change', [approved]);
    await flushPromises();

    await button(wrapper, 'page.finance.withdrawal.batchPaid').trigger('click');
    await flushPromises();

    expect(runtime.api.getAdminWithdrawalPage).toHaveBeenCalledOnce();
    expect(
      button(wrapper, 'page.finance.withdrawal.batchPaid').attributes(
        'disabled',
      ),
    ).toBeUndefined();
    wrapper.unmount();
  });

  it('does not show state actions for a rejected withdrawal', async () => {
    runtime.api.getAdminWithdrawalPage.mockResolvedValue({
      list: [{ id: 'WITH-1', status: 'REJECTED' }],
      totalCount: 1,
    });
    const wrapper = mountPage(WithdrawalPage);
    await flushPromises();

    expect(wrapper.text()).not.toContain('page.finance.withdrawal.approve');
    expect(wrapper.text()).not.toContain('page.finance.withdrawal.reject');
    expect(wrapper.text()).not.toContain('page.finance.withdrawal.paid');
    expect(
      button(wrapper, 'page.finance.withdrawal.batchPaid').attributes(
        'disabled',
      ),
    ).toBeDefined();
    wrapper.unmount();
  });
});
