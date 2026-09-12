/* eslint-disable vue/one-component-per-file -- Inline stubs keep the page contract test focused. */
import { flushPromises, mount } from '@vue/test-utils';

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import StatisticsDashboard from '../modules/statistics-dashboard.vue';

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((promiseResolve) => {
    resolve = promiseResolve;
  });
  return { promise, resolve };
}

const runtime = vi.hoisted(() => ({
  api: {
    getStatisticsOverview: vi.fn(),
    getStatisticsRange: vi.fn(),
    StatisticsApi: { Granularities: ['HOUR', 'DAY'] },
  },
  chartClears: 0,
  chartRenders: [] as unknown[],
  warning: vi.fn(),
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/locales', () => ({
  useI18n: () => ({ locale: { value: 'en-US' } }),
}));
vi.mock('@vben/utils', async (importOriginal) => {
  const original = await importOriginal<typeof import('@vben/utils')>();
  return {
    ...original,
    getCurrentTimezone: () => 'Africa/Lagos',
  };
});

vi.mock('@vben/plugins/echarts', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    EchartsUI: defineComponent({
      setup() {
        return () => h('div', { class: 'chart' });
      },
    }),
    useEcharts: () => ({
      getChartInstance: () => ({
        clear: () => {
          runtime.chartClears += 1;
        },
      }),
      renderEcharts: (options: unknown) => {
        runtime.chartRenders.push(options);
        return Promise.resolve(null);
      },
    }),
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    IconifyIcon: defineComponent({
      props: { icon: { default: '', type: String } },
      setup(props) {
        return () => h('span', { 'data-icon': props.icon });
      },
    }),
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    Page: defineComponent({
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    VbenButton: defineComponent({
      setup(_props, { slots }) {
        return () => h('button', slots.default?.());
      },
    }),
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const popover = () =>
    defineComponent({
      props: { visible: { default: false, type: Boolean } },
      emits: ['update:visible'],
      setup(props, { emit, slots }) {
        return () =>
          h('div', [
            h(
              'div',
              { onClick: () => emit('update:visible', !props.visible) },
              slots.reference?.(),
            ),
            props.visible ? slots.default?.() : null,
          ]);
      },
    });
  return {
    ElAlert: defineComponent({
      props: { title: { default: '', type: String } },
      setup(props) {
        return () => h('div', props.title);
      },
    }),
    ElDatePicker: defineComponent({
      name: 'ElDatePicker',
      props: { modelValue: { default: null, type: Array } },
      emits: ['update:modelValue'],
      setup() {
        return () => h('div');
      },
    }),
    ElMessage: { warning: runtime.warning },
    ElOption: defineComponent({
      props: {
        label: { default: '', type: String },
        value: { default: '', type: String },
      },
      setup(props) {
        return () => h('option', { value: props.value }, props.label);
      },
    }),
    ElPopover: popover(),
    ElSelect: defineComponent({
      props: { modelValue: { default: '', type: String } },
      emits: ['update:modelValue'],
      setup(props, { emit, slots }) {
        return () =>
          h(
            'select',
            {
              onChange: (event: Event) =>
                emit(
                  'update:modelValue',
                  (event.target as HTMLSelectElement).value,
                ),
              value: props.modelValue,
            },
            slots.default?.(),
          );
      },
    }),
  };
});

describe('statistics page', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-08-28T03:47:19.000Z'));
    vi.clearAllMocks();
    runtime.chartRenders.length = 0;
    runtime.chartClears = 0;
    runtime.api.getStatisticsOverview.mockResolvedValue({
      currentOnlineCustomerCount: '4',
      todayActiveCustomerCount: '9',
      todayDepositAmount: '150.25',
      todayDepositCustomerCount: '2',
      todayFirstDepositCustomerCount: '1',
      todayInvitedEverDepositedCustomerCount: '2',
      todayInvitedRegistrationCustomerCount: '5',
      todayDirectEverDepositedCustomerCount: '3',
      todayDirectRegistrationCustomerCount: '7',
      todayNewCustomerCount: '3',
      todayWithdrawalAmount: '80.00',
      todayWorkEarningAmount: '12.50',
      totalCustomerCount: '30',
      totalDepositAmount: '900.50',
      totalDepositCustomerCount: '12',
      totalInvitedEverDepositedCustomerCount: '11',
      totalInvitedRegistrationCustomerCount: '25',
      totalDirectEverDepositedCustomerCount: '13',
      totalDirectRegistrationCustomerCount: '27',
      totalWithdrawalAmount: '400.00',
      totalWorkEarningAmount: '120.00',
    });
    runtime.api.getStatisticsRange.mockResolvedValue({
      points: [
        {
          activeCustomerCount: '4',
          bucketStart: '2026-08-27T23:00:00Z',
          depositAmount: '100.25',
          depositCustomerCount: '2',
          firstDepositCustomerCount: '1',
          invitedRegistrationCustomerCount: '2',
          invitedEverDepositedCustomerCount: '1',
          directRegistrationCustomerCount: '1',
          directEverDepositedCustomerCount: '0',
          newCustomerCount: '3',
          withdrawalAmount: '40.00',
        },
      ],
      summary: {
        activeCustomerCount: '8',
        depositAmount: '700.25',
        depositCustomerCount: '7',
        firstDepositCustomerCount: '3',
        invitedRegistrationCustomerCount: '6',
        invitedEverDepositedCustomerCount: '3',
        directRegistrationCustomerCount: '4',
        directEverDepositedCustomerCount: '2',
        newCustomerCount: '10',
        withdrawalAmount: '300.00',
      },
    });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('reserves the overview and range card layout during the initial load', async () => {
    runtime.api.getStatisticsOverview.mockReturnValueOnce(
      new Promise(() => {}),
    );
    runtime.api.getStatisticsRange.mockReturnValueOnce(new Promise(() => {}));

    const wrapper = mount(StatisticsDashboard);
    await wrapper.vm.$nextTick();

    expect(
      wrapper.findAll('.statistics-dashboard__metric-card--loading'),
    ).toHaveLength(12);
    expect(
      wrapper.findAll('.statistics-dashboard__range-card--loading'),
    ).toHaveLength(10);
    expect(wrapper.findAll('.statistics-dashboard__chart-card')).toHaveLength(
      2,
    );
    expect(
      wrapper.find('.statistics-dashboard__metrics').attributes('aria-busy'),
    ).toBe('true');
    expect(
      wrapper
        .find('.statistics-dashboard__query-panel')
        .attributes('aria-busy'),
    ).toBe('true');
    wrapper.unmount();
  });

  it('loads the operating overview and default seven-date trend', async () => {
    const wrapper = mount(StatisticsDashboard);
    await flushPromises();

    expect(runtime.api.getStatisticsOverview).toHaveBeenCalledWith({
      from: '2026-08-27T23:00:00.000Z',
      to: '2026-08-28T03:47:19.000Z',
    });
    expect(runtime.api.getStatisticsRange).toHaveBeenCalledWith({
      from: '2026-08-21T23:00:00.000Z',
      granularity: 'DAY',
      timezone: 'Africa/Lagos',
      to: '2026-08-28T03:47:19.000Z',
    });
    expect(wrapper.text()).not.toContain('page.statistics.overview.title');
    expect(wrapper.text()).toContain('page.statistics.trend.customerTitle');
    expect(wrapper.text()).toContain('page.statistics.trend.financeTitle');
    expect(wrapper.text()).toContain('150.25');
    expect(wrapper.findAll('.statistics-dashboard__metric-card')).toHaveLength(
      12,
    );
    expect(wrapper.findAll('.statistics-dashboard__metric-icon')).toHaveLength(
      12,
    );
    const metricCards = wrapper.findAll('.statistics-dashboard__metric-card');
    expect(
      metricCards.map((card) =>
        card.get('.statistics-dashboard__metric-title').text(),
      ),
    ).toEqual([
      'page.statistics.metrics.customerCount',
      'page.statistics.metrics.depositCustomerCount',
      'page.statistics.metrics.firstDepositCustomerCount',
      'page.statistics.metrics.invitedRegistrationCustomerCount',
      'page.statistics.metrics.invitedEverDepositedCustomerCount',
      'page.statistics.metrics.directRegistrationCustomerCount',
      'page.statistics.metrics.directEverDepositedCustomerCount',
      'page.statistics.metrics.depositAmount',
      'page.statistics.metrics.withdrawalAmount',
      'page.statistics.period.currentOnline',
      'page.statistics.period.todayActive',
      'page.statistics.metrics.workEarningAmount',
    ]);
    expect(metricCards[3]?.text()).toContain(
      'page.statistics.metrics.invitedRegistrationCustomerCount',
    );
    expect(metricCards[3]?.text()).toContain('page.statistics.period.today');
    expect(metricCards[3]?.text()).toContain('5');
    expect(metricCards[3]?.text()).toContain(
      'page.statistics.period.cumulative',
    );
    expect(metricCards[3]?.text()).toContain('25');
    expect(metricCards[4]?.text()).toContain(
      'page.statistics.metrics.invitedEverDepositedCustomerCount',
    );
    expect(metricCards[4]?.text()).toContain('2');
    expect(metricCards[4]?.text()).toContain('11');
    expect(metricCards[5]?.text()).toContain('7');
    expect(metricCards[5]?.text()).toContain('27');
    expect(metricCards[6]?.text()).toContain('3');
    expect(metricCards[6]?.text()).toContain('13');
    expect(metricCards[9]?.text()).toContain('4');
    expect(metricCards[9]?.text()).not.toContain('9');
    expect(metricCards[10]?.text()).toContain('9');
    expect(metricCards[10]?.text()).not.toContain('4');
    expect(
      [7, 8, 11].map((index) =>
        metricCards[index]
          ?.get('.statistics-dashboard__metric-currency')
          .text(),
      ),
    ).toEqual(['NGN', 'NGN', 'NGN']);
    for (const index of [7, 8, 11]) {
      expect(
        metricCards[index]
          ?.get('.statistics-dashboard__metric-value-number')
          .text(),
      ).not.toContain('NGN');
    }
    expect(wrapper.find('.statistics-dashboard__filter-bar').exists()).toBe(
      true,
    );
    expect(wrapper.find('.statistics-dashboard__range-trigger').text()).toBe(
      'page.statistics.rangePresets.last7Days',
    );
    await wrapper.find('.statistics-dashboard__range-trigger').trigger('click');
    expect(
      wrapper.findAll('.statistics-dashboard__preset-button'),
    ).toHaveLength(8);
    expect(wrapper.find('.statistics-dashboard__refresh-button').text()).toBe(
      'page.statistics.actions.refresh',
    );
    expect(
      wrapper.find('.statistics-dashboard__refresh-button').classes(),
    ).toContain('shadow-none');
    expect(
      wrapper.find('.statistics-dashboard__granularity-select').exists(),
    ).toBe(true);
    expect(wrapper.findAll('.statistics-dashboard__range-card')).toHaveLength(
      10,
    );
    expect(wrapper.findAll('.statistics-dashboard__chart-card')).toHaveLength(
      2,
    );
    expect(runtime.chartRenders).toHaveLength(2);
    expect(runtime.chartRenders[0]).toHaveProperty('series.length', 8);
    expect(runtime.chartRenders[0]).toMatchObject({
      series: expect.arrayContaining([
        expect.objectContaining({
          name: 'page.statistics.metrics.invitedRegistrationCustomerCount',
          data: ['2'],
        }),
        expect.objectContaining({
          name: 'page.statistics.metrics.directEverDepositedCustomerCount',
          data: ['0'],
        }),
      ]),
    });
    expect((runtime.chartRenders[0] as { color?: string[] }).color).toEqual([
      '#3b82f6',
      '#10b981',
      '#8b5cf6',
      '#06b6d4',
      '#f59e0b',
      '#f43f5e',
      '#6366f1',
      '#84cc16',
    ]);
    expect((runtime.chartRenders[1] as { color?: string[] }).color).toEqual([
      '#10b981',
      '#f43f5e',
    ]);
    expect(
      (
        runtime.chartRenders[0] as {
          xAxis?: { axisLabel?: { rotate?: number }; data?: string[] };
        }
      ).xAxis,
    ).toMatchObject({
      axisLabel: { rotate: 35 },
      data: ['08/28/2026'],
    });
    wrapper.unmount();
  });

  it('applies the selected preset and refreshes the overview and trends', async () => {
    const wrapper = mount(StatisticsDashboard);
    await flushPromises();
    vi.clearAllMocks();

    await wrapper.find('.statistics-dashboard__range-trigger').trigger('click');
    await wrapper.find('[data-preset="LAST_MONTH"]').trigger('click');
    await flushPromises();

    expect(runtime.api.getStatisticsOverview).not.toHaveBeenCalled();
    expect(runtime.api.getStatisticsRange).not.toHaveBeenCalled();
    expect(wrapper.find('.statistics-dashboard__range-popover').exists()).toBe(
      true,
    );
    expect(wrapper.find('.statistics-dashboard__range-trigger').text()).toBe(
      'page.statistics.rangePresets.last7Days',
    );
    expect(
      wrapper
        .find('[data-preset="LAST_MONTH"]')
        .classes('statistics-dashboard__preset-button--active'),
    ).toBe(true);

    await wrapper.find('.statistics-dashboard__range-apply').trigger('click');
    await flushPromises();

    expect(wrapper.find('.statistics-dashboard__range-popover').exists()).toBe(
      false,
    );
    expect(wrapper.find('.statistics-dashboard__range-trigger').text()).toBe(
      'page.statistics.rangePresets.lastMonth',
    );
    expect(runtime.api.getStatisticsOverview).toHaveBeenCalledTimes(1);
    expect(runtime.api.getStatisticsRange).toHaveBeenCalledWith({
      from: '2026-06-30T23:00:00.000Z',
      granularity: 'DAY',
      timezone: 'Africa/Lagos',
      to: '2026-07-31T22:59:59.000Z',
    });
    wrapper.unmount();
  });

  it('applies a custom range and refreshes the statistics', async () => {
    const wrapper = mount(StatisticsDashboard);
    await flushPromises();
    vi.clearAllMocks();

    await wrapper.find('.statistics-dashboard__range-trigger').trigger('click');
    wrapper
      .findComponent({ name: 'ElDatePicker' })
      .vm.$emit('update:modelValue', [
        '2026-08-27 01:00:00',
        '2026-08-28 02:00:00',
      ]);
    await wrapper.find('.statistics-dashboard__range-apply').trigger('click');
    await flushPromises();

    expect(runtime.api.getStatisticsOverview).toHaveBeenCalledTimes(1);
    expect(runtime.api.getStatisticsRange).toHaveBeenCalledWith({
      from: '2026-08-27T00:00:00.000Z',
      granularity: 'DAY',
      timezone: 'Africa/Lagos',
      to: '2026-08-28T01:00:00.000Z',
    });
    const customRangeLabel = wrapper
      .find('.statistics-dashboard__range-trigger')
      .text();
    expect(customRangeLabel).toContain('8/27/2026');
    expect(customRangeLabel).toContain('8/28/2026');
    wrapper.unmount();
  });

  it('refreshes with the granularity selected from the dropdown', async () => {
    const wrapper = mount(StatisticsDashboard);
    await flushPromises();
    vi.clearAllMocks();

    await wrapper
      .find('.statistics-dashboard__granularity-select')
      .setValue('HOUR');
    await wrapper.find('.statistics-dashboard__range-trigger').trigger('click');
    await wrapper.find('[data-preset="LAST_24_HOURS"]').trigger('click');
    await wrapper.find('.statistics-dashboard__range-apply').trigger('click');
    await flushPromises();

    expect(runtime.warning).not.toHaveBeenCalled();
    expect(runtime.api.getStatisticsRange).toHaveBeenCalledWith({
      from: '2026-08-27T03:47:19.000Z',
      granularity: 'HOUR',
      timezone: 'Africa/Lagos',
      to: '2026-08-28T03:47:19.000Z',
    });
    expect(
      (
        runtime.chartRenders[runtime.chartRenders.length - 2] as {
          xAxis?: { data?: string[] };
        }
      ).xAxis?.data,
    ).toEqual(['00:00']);
    wrapper.unmount();
  });

  it('keeps the previous range cards and trends visible while refreshing', async () => {
    const wrapper = mount(StatisticsDashboard);
    await flushPromises();
    const previousClearCount = runtime.chartClears;
    const previousRenderCount = runtime.chartRenders.length;
    const pendingRange = deferred<{
      points: Array<Record<string, string>>;
      summary: Record<string, string>;
    }>();
    runtime.api.getStatisticsRange.mockReturnValueOnce(pendingRange.promise);

    await wrapper
      .find('.statistics-dashboard__refresh-button')
      .trigger('click');
    await wrapper.vm.$nextTick();

    expect(
      wrapper
        .find('.statistics-dashboard__query-panel')
        .attributes('aria-busy'),
    ).toBe('true');
    expect(wrapper.findAll('.statistics-dashboard__range-card')).toHaveLength(
      10,
    );
    expect(wrapper.text()).toContain('700.25');
    expect(runtime.chartClears).toBe(previousClearCount);

    pendingRange.resolve({
      points: [
        {
          activeCustomerCount: '5',
          bucketStart: '2026-08-28T00:00:00Z',
          depositAmount: '200.50',
          depositCustomerCount: '3',
          firstDepositCustomerCount: '2',
          newCustomerCount: '4',
          withdrawalAmount: '50.00',
        },
      ],
      summary: {
        activeCustomerCount: '9',
        depositAmount: '901.50',
        depositCustomerCount: '8',
        firstDepositCustomerCount: '4',
        newCustomerCount: '11',
        withdrawalAmount: '350.00',
      },
    });
    await flushPromises();

    expect(wrapper.text()).toContain('901.50');
    expect(runtime.chartClears).toBe(previousClearCount);
    expect(runtime.chartRenders).toHaveLength(previousRenderCount + 2);
    wrapper.unmount();
  });

  it('clears stale trends and shows a retry state when a range query fails', async () => {
    const wrapper = mount(StatisticsDashboard);
    await flushPromises();
    const previousClearCount = runtime.chartClears;
    runtime.api.getStatisticsRange.mockRejectedValueOnce(
      new Error('range unavailable'),
    );

    await wrapper
      .find('.statistics-dashboard__refresh-button')
      .trigger('click');
    await flushPromises();

    expect(runtime.chartClears).toBe(previousClearCount + 2);
    expect(wrapper.text()).toContain('page.statistics.messages.loadFailed');
    wrapper.unmount();
  });

  it('shows an error state when the overview query fails', async () => {
    runtime.api.getStatisticsOverview.mockRejectedValueOnce(
      new Error('overview unavailable'),
    );

    const wrapper = mount(StatisticsDashboard);
    await flushPromises();

    expect(wrapper.text()).toContain('page.statistics.messages.loadFailed');
    expect(wrapper.findAll('.statistics-dashboard__metric-card')).toHaveLength(
      0,
    );
    wrapper.unmount();
  });
});
