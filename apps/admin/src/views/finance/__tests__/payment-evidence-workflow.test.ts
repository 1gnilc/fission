/* eslint-disable vue/one-component-per-file -- Local stubs keep payment evidence behavior focused. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import PaymentEvidence from '../components/payment-evidence.vue';

interface GridConfig {
  gridOptions: {
    height?: number | string;
    proxyConfig: {
      ajax: {
        query: (context: {
          page: { currentPage: number; pageSize: number };
        }) => Promise<{ list: Array<Record<string, unknown>>; total: number }>;
      };
    };
    rowConfig?: { height?: number; keyField: string };
  };
}

function deferred<T>() {
  let reject!: (reason?: unknown) => void;
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((promiseResolve, promiseReject) => {
    resolve = promiseResolve;
    reject = promiseReject;
  });
  return { promise, reject, resolve };
}

const runtime = vi.hoisted(() => ({
  api: {
    getPaymentTransactionData: vi.fn(),
    getProviderCallbackLogPage: vi.fn(),
    getProviderCallbackPayload: vi.fn(),
  },
  gridConfig: undefined as GridConfig | undefined,
}));

vi.mock('#/api/finance', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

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
              rows.value.map((row) =>
                h('div', { class: 'callback-row' }, [
                  slots.callbackResult?.({ row }),
                  slots.paymentResult?.({ row }),
                  slots.paymentReferences?.({ row }),
                  slots.messageAndAction?.({ row }),
                ]),
              ),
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
          [
            props.loading ? h('span', { 'data-el-loading-icon': '' }) : null,
            slots.default?.(),
          ],
        );
    },
  });
  const Popover = defineComponent({
    props: {
      trigger: { default: '', type: String },
      width: { default: undefined, type: [Number, String] },
    },
    emits: ['show'],
    setup(props, { emit, slots }) {
      return () =>
        h(
          'div',
          {
            'data-popover-trigger': props.trigger,
            'data-popover-width': props.width,
            onClick: () => emit('show'),
          },
          [slots.reference?.(), slots.default?.()],
        );
    },
  });
  return {
    ElAlert: defineComponent({
      props: { title: { default: '', type: String } },
      setup(props, { slots }) {
        return () => h('div', [props.title, slots.default?.()]);
      },
    }),
    ElButton: Button,
    ElPopover: Popover,
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    IconifyIcon: defineComponent({
      inheritAttrs: false,
      props: { icon: { default: '', type: String } },
      setup:
        (props, { attrs }) =>
        () =>
          h('span', { ...attrs, 'data-icon': props.icon }),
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

describe('payment Transaction evidence', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.gridConfig = undefined;
    runtime.api.getPaymentTransactionData.mockResolvedValue({
      requestData: 'provider request',
      responseData: 'provider response',
    });
    runtime.api.getProviderCallbackLogPage.mockResolvedValue({
      list: [
        {
          amount: '1250.00',
          createTime: '2026-08-28T10:15:00Z',
          httpStatus: 200,
          id: 'LOG-1',
          message: 'Callback applied',
          outcome: 'SUCCEEDED',
          paymentNo: 'PAYMENT-1',
          paymentSubTransactionId: 'SUB-1',
          paymentType: 'INITIAL',
          result: 'APPLIED',
        },
      ],
      totalCount: 1,
    });
    runtime.api.getProviderCallbackPayload.mockResolvedValue({
      payload: 'callback payload',
    });
  });

  it('loads synchronous data, callback logs, and payload only on demand', async () => {
    const wrapper = mount(PaymentEvidence, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
      props: {
        paymentTransactionId: 'ATTEMPT-OLD',
        transactionNo: 'PT-OLD',
      },
    });

    expect(runtime.api.getPaymentTransactionData).not.toHaveBeenCalled();
    expect(runtime.api.getProviderCallbackLogPage).not.toHaveBeenCalled();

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
      'ATTEMPT-OLD',
    );
    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledWith({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'PT-OLD',
    });
    expect(wrapper.text()).toContain('provider request');
    expect(wrapper.text()).toContain('provider response');
    expect(wrapper.text()).toContain('callback payload');
    expect(
      wrapper
        .get('[data-popover-trigger="click"]')
        .attributes('data-popover-width'),
    ).toBe('min(35rem, calc(100vw - 2rem))');
    expect(wrapper.get('.payment-evidence__payload-popover').text()).toContain(
      'callback payload',
    );
    expect(runtime.gridConfig?.gridOptions.height).toBe(360);
  });

  it('groups only related callback evidence and keeps callback rows compact', async () => {
    const wrapper = mount(PaymentEvidence, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
      props: {
        paymentTransactionId: 'ATTEMPT-OLD',
        transactionNo: 'PT-OLD',
      },
    });

    await button(
      wrapper,
      'page.finance.paymentTransaction.callbackLogs',
    ).trigger('click');
    await flushPromises();

    expect(runtime.gridConfig?.gridOptions.rowConfig).toEqual({
      height: 56,
      keyField: 'id',
    });
    expect(wrapper.get('.payment-evidence__callback-result').text()).toContain(
      'APPLIED',
    );
    expect(wrapper.get('.payment-evidence__callback-result').text()).toContain(
      'HTTP 200',
    );
    expect(wrapper.get('.payment-evidence__payment-result').text()).toContain(
      'page.finance.paymentSubTransactionTypes.INITIAL',
    );
    expect(wrapper.get('.payment-evidence__payment-result').text()).toContain(
      'page.finance.paymentSubTransactionOutcomes.SUCCEEDED',
    );
    expect(
      wrapper.get('.payment-evidence__payment-references').text(),
    ).toContain('SUB-1');
    expect(
      wrapper.get('.payment-evidence__payment-references').text(),
    ).toContain('PAYMENT-1');
    expect(wrapper.get('.payment-evidence__message').text()).toContain(
      'Callback applied',
    );
  });

  it('refreshes synchronous evidence with one request and unlocks after a failed refresh', async () => {
    const wrapper = mount(PaymentEvidence, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
      props: {
        paymentTransactionId: 'ATTEMPT-OLD',
        transactionNo: 'PT-OLD',
      },
    });

    await button(
      wrapper,
      'page.finance.paymentTransaction.clickToLoad',
    ).trigger('click');
    await flushPromises();

    const failedRefresh = deferred<{
      requestData: null | string;
      responseData: null | string;
    }>();
    runtime.api.getPaymentTransactionData.mockReturnValueOnce(
      failedRefresh.promise,
    );
    const refreshButtons = wrapper.findAll(
      '.payment-evidence__synchronous-data [aria-label="page.finance.common.refresh"]',
    );
    expect(refreshButtons).toHaveLength(2);
    const refreshButton = refreshButtons[0];
    const responseRefreshButton = refreshButtons[1];
    if (!refreshButton || !responseRefreshButton)
      throw new Error('Synchronous refresh buttons are missing');
    expect(refreshButton.attributes('title')).toBe(
      'page.finance.common.refresh',
    );

    await refreshButton.trigger('click');
    expect(refreshButton.attributes('disabled')).toBeDefined();
    expect(
      refreshButton.findAll(
        '[data-el-loading-icon], [data-icon="lucide:refresh-cw"]',
      ),
    ).toHaveLength(1);
    expect(
      refreshButton.get('[data-icon="lucide:refresh-cw"]').classes(),
    ).toContain('animate-spin');
    expect(wrapper.text()).toContain('provider request');
    expect(wrapper.text()).toContain('provider response');
    failedRefresh.reject(new Error('refresh failed'));
    await flushPromises();

    expect(refreshButton.attributes('disabled')).toBeUndefined();
    expect(
      refreshButton.get('[data-icon="lucide:refresh-cw"]').classes(),
    ).not.toContain('animate-spin');
    expect(wrapper.text()).not.toContain('provider request');
    expect(wrapper.text()).toContain('page.finance.messages.loadFailed');

    runtime.api.getPaymentTransactionData.mockResolvedValueOnce({
      requestData: 'fresh request',
      responseData: 'fresh response',
    });
    await responseRefreshButton.trigger('click');
    await flushPromises();

    expect(runtime.api.getPaymentTransactionData).toHaveBeenCalledTimes(3);
    expect(wrapper.text()).toContain('fresh request');
    expect(wrapper.text()).toContain('fresh response');
  });

  it('refreshes callback logs from their heading and restores the refresh control after failure', async () => {
    const wrapper = mount(PaymentEvidence, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
      props: {
        paymentTransactionId: 'ATTEMPT-OLD',
        transactionNo: 'PT-OLD',
      },
    });

    await button(
      wrapper,
      'page.finance.paymentTransaction.callbackLogs',
    ).trigger('click');
    await flushPromises();

    const failedRefresh = deferred<{
      list: Array<Record<string, unknown>>;
      totalCount: number;
    }>();
    runtime.api.getProviderCallbackLogPage.mockReturnValueOnce(
      failedRefresh.promise,
    );
    const refreshButton = wrapper.get(
      '.payment-evidence__callback-heading [aria-label="page.finance.common.refresh"]',
    );

    await refreshButton.trigger('click');
    expect(refreshButton.attributes('disabled')).toBeDefined();
    expect(wrapper.text()).toContain('Callback applied');
    expect(wrapper.text()).toContain('page.finance.paymentTransaction.payload');
    failedRefresh.reject(new Error('refresh failed'));
    await flushPromises();

    expect(refreshButton.attributes('disabled')).toBeUndefined();
    expect(wrapper.text()).toContain('page.finance.messages.loadFailed');
    expect(wrapper.text()).not.toContain(
      'page.finance.paymentTransaction.payload',
    );

    runtime.api.getProviderCallbackLogPage.mockResolvedValueOnce({
      list: [{ id: 'LOG-2' }],
      totalCount: 1,
    });
    await refreshButton.trigger('click');
    await flushPromises();

    expect(runtime.api.getProviderCallbackLogPage).toHaveBeenCalledTimes(3);
  });
});
