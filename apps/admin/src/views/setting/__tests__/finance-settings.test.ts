/* eslint-disable vue/one-component-per-file -- Inline stubs keep the settings workflows self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import ReferralTierPage from '../../finance/referral-tier/index.vue';
import PaymentSettingPage from '../payment/index.vue';
import ReferralLevelSettingPage from '../referral-level/index.vue';
import WithdrawalSettingPage from '../withdrawal/index.vue';
import WorkSettingPage from '../work/index.vue';

const runtime = vi.hoisted(() => ({
  accessCodes: [] as string[],
  api: {
    SettingApi: {
      Weekdays: [
        'MONDAY',
        'TUESDAY',
        'WEDNESDAY',
        'THURSDAY',
        'FRIDAY',
        'SATURDAY',
        'SUNDAY',
      ],
    },
    getPaymentSetting: vi.fn(),
    getReferralLevelSetting: vi.fn(),
    getReferralTierRules: vi.fn(),
    getWithdrawalSetting: vi.fn(),
    getWorkSetting: vi.fn(),
    updatePaymentSetting: vi.fn(),
    updateReferralLevelSetting: vi.fn(),
    updateReferralTierRules: vi.fn(),
    updateWithdrawalSetting: vi.fn(),
    updateWorkSetting: vi.fn(),
  },
  confirm: vi.fn(),
  errorHandler: vi.fn(),
  leaveGuards: [] as Array<() => Promise<boolean>>,
  query: vi.fn(),
  tableRowsKey: Symbol('settingsTableRows'),
}));

vi.mock('vue-router', () => ({
  onBeforeRouteLeave: (guard: () => Promise<boolean>) => {
    runtime.leaveGuards.push(guard);
  },
}));
vi.mock('#/api/setting', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h, onMounted, ref } = await import('vue');
  return {
    useVbenVxeGrid: (config: {
      gridOptions: {
        proxyConfig: {
          ajax: {
            query: () => Promise<{
              list: Array<Record<string, unknown>>;
              total: number;
            }>;
          };
        };
      };
    }) => {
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
              ...rows.value.map((row) =>
                h('div', [
                  slots.tier?.({ row }),
                  slots.threshold?.({ row }),
                  slots.rate?.({ row }),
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
      name: 'FinanceSettingPageStub',
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    VbenButton: Button,
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h, inject, onMounted, provide, toRef } =
    await import('vue');
  const checkboxGroupKey = Symbol('checkboxGroup');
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
  const ElInput = defineComponent({
    name: 'ElInput',
    inheritAttrs: false,
    props: {
      modelModifiers: { default: () => ({}), type: Object },
      modelValue: { default: '', type: [Number, String] },
      type: { default: '', type: String },
    },
    emits: ['update:modelValue'],
    setup(props, { attrs, emit, slots }) {
      return () => {
        const tag = props.type === 'textarea' ? 'textarea' : 'input';
        return h(
          tag,
          {
            ...attrs,
            type: props.type === 'textarea' ? undefined : props.type,
            value: props.modelValue,
            onInput: (event: Event) => {
              const value = (event.target as HTMLInputElement).value;
              emit(
                'update:modelValue',
                Reflect.get(props.modelModifiers, 'number')
                  ? Number(value)
                  : value,
              );
            },
          },
          slots.default?.(),
        );
      };
    },
  });
  const ElInputNumber = defineComponent({
    name: 'ElInputNumber',
    inheritAttrs: false,
    props: { modelValue: { default: 0, type: Number } },
    emits: ['update:modelValue'],
    setup(props, { attrs, emit }) {
      onMounted(() => {
        if (typeof props.modelValue !== 'number') {
          emit('update:modelValue', Number(props.modelValue));
        }
      });
      return () =>
        h('input', {
          ...attrs,
          type: 'number',
          value: props.modelValue,
          onInput: (event: Event) =>
            emit(
              'update:modelValue',
              Number((event.target as HTMLInputElement).value),
            ),
        });
    },
  });
  const ElCheckboxGroup = defineComponent({
    name: 'ElCheckboxGroup',
    props: { modelValue: { default: () => [], type: Array } },
    emits: ['update:modelValue'],
    setup(props, { emit, slots }) {
      provide(checkboxGroupKey, {
        modelValue: toRef(props, 'modelValue'),
        update: (value: unknown[]) => emit('update:modelValue', value),
      });
      return () => h('div', slots.default?.());
    },
  });
  const ElCheckbox = defineComponent({
    name: 'ElCheckbox',
    props: { value: { required: true, type: String } },
    setup(props, { slots }) {
      const group = inject<{
        modelValue: { value: unknown[] };
        update: (value: unknown[]) => void;
      }>(checkboxGroupKey);
      if (!group) throw new Error('ElCheckbox requires ElCheckboxGroup');
      return () =>
        h('label', [
          h('input', {
            checked: group.modelValue.value.includes(props.value),
            onChange: (event: Event) => {
              const checked = (event.target as HTMLInputElement).checked;
              const values = group.modelValue.value.filter(
                (value) => value !== props.value,
              );
              group.update(checked ? [...values, props.value] : values);
            },
            type: 'checkbox',
            value: props.value,
          }),
          slots.default?.(),
        ]);
    },
  });
  const ElOption = defineComponent({
    name: 'ElOption',
    props: {
      label: { default: '', type: String },
      value: { required: true, type: String },
    },
    setup(props) {
      return () => h('option', { value: props.value }, props.label);
    },
  });
  const ElSelect = defineComponent({
    name: 'ElSelect',
    inheritAttrs: false,
    props: { modelValue: { default: '', type: String } },
    emits: ['update:modelValue'],
    setup(props, { attrs, emit, slots }) {
      return () =>
        h(
          'select',
          {
            ...attrs,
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
  });
  const ElSwitch = defineComponent({
    name: 'ElSwitch',
    props: { modelValue: Boolean },
    emits: ['update:modelValue'],
    setup(props, { emit }) {
      return () =>
        h('input', {
          checked: props.modelValue,
          onChange: (event: Event) =>
            emit(
              'update:modelValue',
              (event.target as HTMLInputElement).checked,
            ),
          type: 'checkbox',
        });
    },
  });
  const ElTimePicker = defineComponent({
    name: 'ElTimePicker',
    props: { modelValue: { default: null, type: String } },
    emits: ['update:modelValue'],
    setup(props, { emit }) {
      return () =>
        h('input', {
          onInput: (event: Event) => {
            const value = (event.target as HTMLInputElement).value;
            emit('update:modelValue', value || null);
          },
          type: 'time',
          value: props.modelValue ?? '',
        });
    },
  });
  const ElTable = defineComponent({
    name: 'ElTable',
    props: { data: { default: () => [], type: Array } },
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
    ElCheckbox,
    ElCheckboxGroup,
    ElForm: defineComponent({
      name: 'ElForm',
      props: { disabled: Boolean },
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    }),
    ElFormItem: container('ElFormItem'),
    ElInput,
    ElInputNumber,
    ElMessage: { error: vi.fn(), success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm },
    ElOption,
    ElSelect,
    ElSwitch,
    ElTable,
    ElTableColumn,
    ElTimePicker,
  };
});

function saveButton(wrapper: ReturnType<typeof mount>) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text().includes('page.rbacCommon.save'));
  if (!result) throw new Error('Save button is missing');
  return result;
}

describe('finance setting workflows', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.accessCodes.length = 0;
    runtime.leaveGuards.length = 0;
    runtime.api.getPaymentSetting.mockResolvedValue({
      redirectOrigins: 'https://one.example.test,https://two.example.test',
    });
    runtime.api.getReferralLevelSetting.mockResolvedValue({
      level1Rate: '3.00',
      level2Rate: '2.00',
      level3Rate: '1.00',
    });
    runtime.api.getReferralTierRules.mockResolvedValue([
      { rate: '0.00', threshold: 0, tier: 'REGULAR' },
      { rate: '13', threshold: 3, tier: 'GOLD' },
      { rate: '16', threshold: 10, tier: 'PLATINUM' },
      { rate: '20', threshold: 20, tier: 'DIAMOND' },
    ]);
    runtime.api.getWithdrawalSetting.mockResolvedValue({
      feeRate: '1.50',
      maxAmount: '100.00',
      minAmount: '10.00',
      submissionEnd: '18:00',
      submissionStart: '09:00',
      submissionTimeZone: 'Africa/Lagos',
      submissionWeekdays: ['MONDAY', 'TUESDAY'],
      submissionWindowEnabled: true,
    });
    runtime.api.getWorkSetting.mockResolvedValue({
      allowedWeekdays: ['MONDAY', 'SATURDAY'],
      timeZone: 'Africa/Lagos',
    });
    runtime.api.updatePaymentSetting.mockResolvedValue(undefined);
    runtime.api.updateReferralLevelSetting.mockResolvedValue(undefined);
    runtime.api.updateReferralTierRules.mockResolvedValue(undefined);
    runtime.api.updateWithdrawalSetting.mockResolvedValue(undefined);
    runtime.api.updateWorkSetting.mockResolvedValue(undefined);
    runtime.confirm.mockResolvedValue(undefined);
  });

  it.each([
    {
      name: 'Payment',
      page: PaymentSettingPage,
      update: runtime.api.updatePaymentSetting,
      selector: 'textarea',
      value: 'https://changed.example.test',
      field: 'redirectOrigins',
    },
    {
      name: 'Work',
      page: WorkSettingPage,
      update: runtime.api.updateWorkSetting,
      selector: 'select',
      value: 'Africa/Accra',
      field: 'timeZone',
    },
    {
      name: 'Referral Level',
      page: ReferralLevelSettingPage,
      update: runtime.api.updateReferralLevelSetting,
      selector: 'input[type="number"]',
      value: '4.00',
      field: 'level1Rate',
    },
    {
      name: 'Withdrawal',
      page: WithdrawalSettingPage,
      update: runtime.api.updateWithdrawalSetting,
      selector: 'input[type="number"]',
      value: '2.00',
      field: 'feeRate',
    },
  ])(
    'locks $name until the save settles and preserves the draft for retry',
    async ({ page, update, selector, value, field }) => {
      const request = Promise.withResolvers<undefined>();
      update.mockReturnValueOnce(request.promise);
      const wrapper = mount(page, {
        global: {
          config: { errorHandler: runtime.errorHandler },
          directives: {
            access: () => undefined,
            loading: (element, binding) => {
              element.dataset.loading = String(binding.value);
            },
          },
        },
      });
      await flushPromises();
      const input = wrapper.get(selector);
      await input.setValue(value);
      await saveButton(wrapper).trigger('click');
      await flushPromises();
      const form = wrapper.findComponent({ name: 'ElForm' });
      expect(form.props('disabled')).toBe(true);
      expect(form.attributes('data-loading')).toBe('true');
      expect(update).toHaveBeenCalledOnce();
      expect(update.mock.calls[0]?.[0][field]).toBe(value);
      // Bypass the disabled button to verify the save handler also rejects reentry.
      wrapper.findComponent({ name: 'ElButton' }).vm.$emit('click');
      await flushPromises();
      expect(update).toHaveBeenCalledOnce();

      request.reject(new Error('save failed'));
      await flushPromises();
      expect(runtime.errorHandler).toHaveBeenCalledOnce();
      expect(form.props('disabled')).toBe(false);
      expect(form.attributes('data-loading')).toBe('false');
      expect(Reflect.get(input.element, 'value')).toBe(value);
      expect(saveButton(wrapper).attributes('disabled')).toBeUndefined();
      await runtime.leaveGuards[0]?.();
      expect(runtime.confirm).toHaveBeenCalledOnce();

      await saveButton(wrapper).trigger('click');
      await flushPromises();
      expect(update).toHaveBeenCalledTimes(2);
      expect(form.props('disabled')).toBe(false);
      expect(saveButton(wrapper).attributes('disabled')).toBeDefined();
      await runtime.leaveGuards[0]?.();
      expect(runtime.confirm).toHaveBeenCalledOnce();
      wrapper.unmount();
    },
  );

  it('normalizes one Payment origin per line and protects dirty navigation', async () => {
    const wrapper = mount(PaymentSettingPage, {
      global: {
        directives: {
          access: {
            mounted(_element, binding) {
              runtime.accessCodes.push(String(binding.value));
            },
          },
          loading: () => undefined,
        },
      },
    });
    await flushPromises();
    const input = wrapper.find('textarea');
    expect(input.element.value).toBe(
      'https://one.example.test\nhttps://two.example.test',
    );
    const leave = runtime.leaveGuards[0];
    if (!leave) throw new Error('Payment Setting leave guard is missing');
    expect(await leave()).toBe(true);
    expect(runtime.confirm).not.toHaveBeenCalled();

    await input.setValue(
      ' https://ONE.example.test\nhttps://two.example.test:443 ',
    );
    await wrapper.vm.$nextTick();

    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    expect(await leave()).toBe(false);
    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updatePaymentSetting).toHaveBeenCalledWith({
      redirectOrigins: 'https://one.example.test,https://two.example.test',
    });
    expect(input.element.value).toBe(
      ' https://ONE.example.test\nhttps://two.example.test:443 ',
    );
    expect(await leave()).toBe(true);
    expect(runtime.confirm).toHaveBeenCalledOnce();
    expect(runtime.api.getPaymentSetting).toHaveBeenCalledOnce();
    expect(runtime.api.getWithdrawalSetting).not.toHaveBeenCalled();
    expect(runtime.accessCodes).toContain('setting:payment:update');
    wrapper.unmount();
  });

  it('rejects non-origin Payment URLs before locking or calling the API', async () => {
    const wrapper = mount(PaymentSettingPage, {
      global: {
        directives: {
          access: () => undefined,
          loading: () => undefined,
        },
      },
    });
    await flushPromises();
    const input = wrapper.find('textarea');
    await input.setValue('https://one.example.test/payment');
    const button = saveButton(wrapper);

    await button.trigger('click');
    await flushPromises();

    expect(runtime.api.updatePaymentSetting).not.toHaveBeenCalled();
    expect(input.element.value).toBe('https://one.example.test/payment');
    expect(button.element.disabled).toBe(false);
    wrapper.unmount();
  });

  it('accepts Payment origins with fragments and submits the origin', async () => {
    const wrapper = mount(PaymentSettingPage, {
      global: {
        directives: {
          access: () => undefined,
          loading: () => undefined,
        },
      },
    });
    await flushPromises();
    const input = wrapper.find('textarea');
    await input.setValue('https://one.example.test/#/fund/deposit');

    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updatePaymentSetting).toHaveBeenCalledWith({
      redirectOrigins: 'https://one.example.test',
    });
    wrapper.unmount();
  });

  it('normalizes Withdrawal amount bounds to whole units', async () => {
    const wrapper = mount(WithdrawalSettingPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    const numbers = wrapper.findAll<HTMLInputElement>('input[type="number"]');
    expect(numbers).toHaveLength(3);
    await numbers[0]?.setValue('2.50');
    await numbers[1]?.setValue('10.00');
    await numbers[2]?.setValue('99999999999999999.00');
    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalSetting).toHaveBeenCalledWith({
      feeRate: '2.50',
      maxAmount: '99999999999999999',
      minAmount: '10',
      submissionEnd: '18:00',
      submissionStart: '09:00',
      submissionTimeZone: 'Africa/Lagos',
      submissionWeekdays: ['MONDAY', 'TUESDAY'],
      submissionWindowEnabled: true,
    });
    expect(runtime.api.getWithdrawalSetting).toHaveBeenCalledOnce();
    expect(runtime.api.getPaymentSetting).not.toHaveBeenCalled();
    expect(numbers[1]?.element.value).toBe('10');
    expect(numbers[2]?.element.value).toBe('99999999999999999');
    wrapper.unmount();
  });

  it('rejects fractional Withdrawal amount bounds before saving', async () => {
    const wrapper = mount(WithdrawalSettingPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    const numbers = wrapper.findAll('input[type="number"]');
    await numbers[1]?.setValue('10.25');

    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalSetting).not.toHaveBeenCalled();
    expect(wrapper.findComponent({ name: 'ElForm' }).props('disabled')).toBe(
      false,
    );
    expect(saveButton(wrapper).attributes('disabled')).toBeUndefined();
    wrapper.unmount();
  });

  it('keeps a cleared Withdrawal time for server validation when its window is disabled', async () => {
    const wrapper = mount(WithdrawalSettingPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    const timeInputs = wrapper.findAll('input[type="time"]');
    expect(timeInputs).toHaveLength(2);
    await timeInputs[0]?.setValue('');

    await saveButton(wrapper).trigger('click');
    await flushPromises();
    expect(runtime.api.updateWithdrawalSetting).not.toHaveBeenCalled();

    const windowSwitch = wrapper
      .findAll('input[type="checkbox"]')
      .find((input) => input.attributes('value') === undefined);
    if (!windowSwitch) throw new Error('Withdrawal window switch is missing');
    await windowSwitch.setValue(false);
    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalSetting).toHaveBeenCalledWith({
      feeRate: '1.50',
      maxAmount: '100',
      minAmount: '10',
      submissionEnd: '18:00',
      submissionStart: null,
      submissionTimeZone: 'Africa/Lagos',
      submissionWeekdays: ['MONDAY', 'TUESDAY'],
      submissionWindowEnabled: false,
    });
    wrapper.unmount();
  });

  it('keeps Work Setting independent from Withdrawal Setting', async () => {
    const wrapper = mount(WorkSettingPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    expect(wrapper.text()).toContain('page.finance.weekdays.MONDAY');
    expect(runtime.api.getWorkSetting).toHaveBeenCalledOnce();
    expect(runtime.api.getWithdrawalSetting).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('keeps edited Work Setting values after failure and retries successfully', async () => {
    runtime.api.updateWorkSetting
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(undefined);
    const wrapper = mount(WorkSettingPage, {
      global: {
        config: { errorHandler: runtime.errorHandler },
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    await wrapper.get('input[value="MONDAY"]').setValue(false);
    await wrapper.get('input[value="SATURDAY"]').setValue(false);
    await wrapper.get('input[value="TUESDAY"]').setValue(true);
    await wrapper.get('select').setValue('Africa/Accra');

    const button = saveButton(wrapper);
    await button.trigger('click');
    await flushPromises();

    expect(runtime.api.updateWorkSetting).toHaveBeenCalledWith({
      allowedWeekdays: ['TUESDAY'],
      timeZone: 'Africa/Accra',
    });
    expect(button.element.disabled).toBe(false);
    expect(
      wrapper.get<HTMLInputElement>('input[value="TUESDAY"]').element.checked,
    ).toBe(true);
    expect(wrapper.get<HTMLSelectElement>('select').element.value).toBe(
      'Africa/Accra',
    );

    await button.trigger('click');
    await flushPromises();
    expect(runtime.api.updateWorkSetting).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('loads and saves only the Referral Level rates', async () => {
    const wrapper = mount(ReferralLevelSettingPage, {
      global: {
        directives: {
          access: {
            mounted(_element, binding) {
              runtime.accessCodes.push(String(binding.value));
            },
          },
          loading: () => undefined,
        },
      },
    });
    await flushPromises();
    const inputs = wrapper.findAll<HTMLInputElement>('input[type="number"]');
    expect(inputs.map((input) => input.element.value)).toEqual([
      '3.00',
      '2.00',
      '1.00',
    ]);
    await inputs[0]?.setValue('4.00');
    await inputs[1]?.setValue('2.50');
    await inputs[2]?.setValue('1.25');

    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updateReferralLevelSetting).toHaveBeenCalledWith({
      level1Rate: '4.00',
      level2Rate: '2.50',
      level3Rate: '1.25',
    });
    expect(runtime.api.getReferralLevelSetting).toHaveBeenCalledOnce();
    expect(runtime.api.getReferralTierRules).not.toHaveBeenCalled();
    expect(runtime.accessCodes).toContain('setting:referral-level:update');
    wrapper.unmount();
  });

  it('lets every Setting page retry its own failed load', async () => {
    const cases = [
      {
        accessCode: 'setting:payment:update',
        load: runtime.api.getPaymentSetting,
        Page: PaymentSettingPage,
      },
      {
        accessCode: 'setting:withdrawal:update',
        load: runtime.api.getWithdrawalSetting,
        Page: WithdrawalSettingPage,
      },
      {
        accessCode: 'setting:work:update',
        load: runtime.api.getWorkSetting,
        Page: WorkSettingPage,
      },
      {
        accessCode: 'setting:referral-level:update',
        load: runtime.api.getReferralLevelSetting,
        Page: ReferralLevelSettingPage,
      },
    ];

    for (const { accessCode, load, Page } of cases) {
      load.mockRejectedValueOnce(new Error('network'));
      const wrapper = mount(Page, {
        global: {
          directives: {
            access: {
              mounted(_element, binding) {
                runtime.accessCodes.push(String(binding.value));
              },
            },
            loading: () => undefined,
          },
        },
      });
      await flushPromises();
      expect(wrapper.text()).toContain('page.finance.common.retry');

      await wrapper.get('button').trigger('click');
      await flushPromises();
      expect(load).toHaveBeenCalledTimes(2);
      expect(wrapper.text()).not.toContain('page.finance.common.retry');
      expect(runtime.accessCodes).toContain(accessCode);
      wrapper.unmount();
    }
  });

  it('shows every Referral Tier through a localized label', async () => {
    const wrapper = mount(ReferralTierPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    for (const tier of ['REGULAR', 'GOLD', 'PLATINUM', 'DIAMOND']) {
      expect(wrapper.text()).toContain(`page.referralTiers.${tier}`);
    }
    expect(wrapper.text()).toContain('0.00%');
    wrapper.unmount();
  });

  it('treats loaded Referral Tier rules as the clean initial value', async () => {
    const wrapper = mount(ReferralTierPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();

    expect(saveButton(wrapper).element.disabled).toBe(true);
    const leave = runtime.leaveGuards[0];
    if (!leave) throw new Error('Referral Tier leave guard is missing');
    expect(await leave()).toBe(true);
    expect(runtime.confirm).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('submits only the three managed Referral Tier rules', async () => {
    const wrapper = mount(ReferralTierPage, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    const inputs = wrapper.findAll('input');
    expect(inputs).toHaveLength(6);
    await inputs[0]?.setValue('4');
    await inputs[1]?.setValue('14.00');
    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updateReferralTierRules).toHaveBeenCalledWith([
      { rate: '14.00', threshold: 4, tier: 'GOLD' },
      { rate: '16', threshold: 10, tier: 'PLATINUM' },
      { rate: '20', threshold: 20, tier: 'DIAMOND' },
    ]);
    wrapper.unmount();
  });
});
