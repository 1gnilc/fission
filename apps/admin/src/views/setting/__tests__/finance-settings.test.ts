/* eslint-disable vue/one-component-per-file -- Inline stubs keep the settings workflows self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import ReferralTierPage from '../../finance/referral-tier/index.vue';
import DomainSettingPage from '../components/domain-setting-page.vue';

const runtime = vi.hoisted(() => ({
  accessCodes: [] as string[],
  api: {
    getPaymentSetting: vi.fn(),
    getReferralLevelSetting: vi.fn(),
    getReferralTierRules: vi.fn(),
    getWithdrawalSetting: vi.fn(),
    updatePaymentSetting: vi.fn(),
    updateReferralLevelSetting: vi.fn(),
    updateReferralTierRules: vi.fn(),
    updateWithdrawalSetting: vi.fn(),
  },
  confirm: vi.fn(),
  leaveGuards: [] as Array<() => Promise<boolean>>,
  query: vi.fn(),
  tableRowsKey: Symbol('settingsTableRows'),
}));

vi.mock('vue-router', () => ({
  onBeforeRouteLeave: (guard: () => Promise<boolean>) => {
    runtime.leaveGuards.push(guard);
  },
}));
vi.mock('#/api', () => runtime.api);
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
    ElForm: container('ElForm'),
    ElFormItem: container('ElFormItem'),
    ElInput,
    ElInputNumber,
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm },
    ElTable,
    ElTableColumn,
    ElTimePicker: ElInput,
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
    runtime.api.getReferralTierRules.mockResolvedValue([
      { rate: '0.00', threshold: 0, tier: 'REGULAR' },
      { rate: '13.00', threshold: 3, tier: 'GOLD' },
      { rate: '16.00', threshold: 10, tier: 'PLATINUM' },
      { rate: '20.00', threshold: 20, tier: 'DIAMOND' },
    ]);
    runtime.api.getWithdrawalSetting.mockResolvedValue({
      feeRate: '1.50',
      maxAmount: '100.00',
      minAmount: '10.00',
      processingEnd: '18:00',
      processingStart: '09:00',
    });
    runtime.api.updatePaymentSetting.mockResolvedValue(undefined);
    runtime.api.updateReferralTierRules.mockResolvedValue(undefined);
    runtime.confirm.mockResolvedValue(undefined);
  });

  it('normalizes one Payment origin per line and protects dirty navigation', async () => {
    const wrapper = mount(DomainSettingPage, {
      props: { kind: 'payment' },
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
    await input.setValue(
      ' https://ONE.example.test\nhttps://two.example.test:443 ',
    );
    await wrapper.vm.$nextTick();

    const leave = runtime.leaveGuards[0];
    if (!leave) throw new Error('Payment Setting leave guard is missing');
    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    expect(await leave()).toBe(false);
    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updatePaymentSetting).toHaveBeenCalledWith({
      redirectOrigins: 'https://one.example.test,https://two.example.test',
    });
    expect(runtime.accessCodes).toContain('setting:payment:update');
    wrapper.unmount();
  });

  it('rejects non-origin Payment URLs before locking or calling the API', async () => {
    const wrapper = mount(DomainSettingPage, {
      props: { kind: 'payment' },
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

  it('uses number inputs while preserving Withdrawal Setting decimal strings', async () => {
    const wrapper = mount(DomainSettingPage, {
      props: { kind: 'withdrawal' },
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await flushPromises();
    const numbers = wrapper.findAll('input[type="number"]');
    expect(numbers).toHaveLength(3);
    await numbers[0]?.setValue('2.50');
    await numbers[1]?.setValue('10.25');
    await numbers[2]?.setValue('99999999999999999.99');
    await saveButton(wrapper).trigger('click');
    await flushPromises();

    expect(runtime.api.updateWithdrawalSetting).toHaveBeenCalledWith({
      feeRate: '2.50',
      maxAmount: '99999999999999999.99',
      minAmount: '10.25',
      processingEnd: '18:00',
      processingStart: '09:00',
    });
    wrapper.unmount();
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
      { rate: '16.00', threshold: 10, tier: 'PLATINUM' },
      { rate: '20.00', threshold: 20, tier: 'DIAMOND' },
    ]);
    wrapper.unmount();
  });
});
