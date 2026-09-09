/* eslint-disable vue/one-component-per-file -- Inline stubs keep the page behavior test self-contained. */
import { flushPromises, mount, shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import SettingLogPage from '../../setting-log/index.vue';
import CustomerSupportPage from '../customer-support.vue';
import RegSettingPage from '../index.vue';

const runtime = vi.hoisted(() => ({
  accessCodes: [] as string[],
  api: {
    getCustomerSupportSettings: vi.fn(),
    getRegSetting: vi.fn(),
    getSettingLogPage: vi.fn(),
    updateCustomerSupportSettings: vi.fn(),
    updateRegSetting: vi.fn(),
  },
  messageBox: { confirm: vi.fn() },
  formConfig: undefined as Record<string, any> | undefined,
  formValues: {} as Record<string, unknown>,
  gridConfig: undefined as Record<string, any> | undefined,
  leaveGuard: undefined as (() => Promise<boolean>) | undefined,
}));

vi.mock('vue-router', () => ({
  onBeforeRouteLeave: (guard: () => Promise<boolean>) => {
    runtime.leaveGuard = guard;
  },
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const chain: Record<string, any> = {};
  chain.refine = vi.fn(() => chain);
  chain.array = vi.fn(() => chain);
  chain.min = vi.fn(() => chain);
  chain.regex = vi.fn(() => chain);
  chain.trim = vi.fn(() => chain);
  return {
    useVbenForm: (config: Record<string, any>) => {
      runtime.formConfig = config;
      return [
        defineComponent({ render: () => null }),
        {
          getValues: vi.fn(async () => ({ ...runtime.formValues })),
          setValues: vi.fn(async (values) => {
            runtime.formValues = { ...runtime.formValues, ...values };
          }),
          validate: vi.fn(async () => ({ valid: true })),
        },
      ];
    },
    z: { array: () => chain, number: () => chain, string: () => chain },
  };
});

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent } = await import('vue');
  return {
    useVbenVxeGrid: (config: Record<string, any>) => {
      runtime.gridConfig = config;
      return [defineComponent({ render: () => null }), {}];
    },
  };
});

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    Page: defineComponent({
      setup(_props, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    VbenButton: defineComponent({
      inheritAttrs: false,
      props: { disabled: Boolean, loading: Boolean },
      setup(props, { attrs, slots }) {
        return () =>
          h(
            'button',
            { ...attrs, disabled: props.disabled || props.loading },
            slots.default?.(),
          );
      },
    }),
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    ElAlert: defineComponent({
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    }),
    ElButton: defineComponent({
      inheritAttrs: false,
      props: { disabled: Boolean, loading: Boolean },
      emits: ['click'],
      setup(props, { attrs, emit, slots }) {
        return () =>
          h(
            'button',
            {
              ...attrs,
              disabled: props.disabled || props.loading,
              onClick: () => emit('click'),
            },
            slots.default?.(),
          );
      },
    }),
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.messageBox.confirm },
  };
});

describe('setting administration pages', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.accessCodes.length = 0;
    runtime.formConfig = undefined;
    runtime.formValues = { regGiftAmount: '0.00' };
    runtime.gridConfig = undefined;
    runtime.leaveGuard = undefined;
    runtime.api.getRegSetting.mockResolvedValue({
      normalRegistrationCountryCodes: ['NG'],
      regGiftAmount: '25.50',
    });
    runtime.api.getCustomerSupportSettings.mockResolvedValue({
      supportHours: '09:00 - 18:00',
      telegramBotLink: 'https://t.me/QualitySupportBot',
      telegramChannelLink: 'https://t.me/channel',
      telegramSupportLink: 'https://t.me/support',
      thirdPartySupportScriptUrl: null,
    });
    runtime.api.getSettingLogPage.mockResolvedValue({
      list: [{ id: '1' }],
      totalCount: 1,
    });
    runtime.api.updateRegSetting.mockResolvedValue(undefined);
    runtime.api.updateCustomerSupportSettings.mockResolvedValue(undefined);
    runtime.messageBox.confirm.mockResolvedValue(undefined);
  });

  it('canonicalizes a changed Decimal Setting before submission', async () => {
    const wrapper = mount(RegSettingPage, {
      global: {
        directives: {
          access: () => undefined,
          loading: () => undefined,
        },
      },
    });
    await flushPromises();

    const countryCodesField = runtime.formConfig?.schema.find(
      ({ fieldName }: { fieldName: string }) =>
        fieldName === 'normalRegistrationCountryCodes',
    );
    expect(countryCodesField).toMatchObject({
      component: 'Select',
      componentProps: {
        allowCreate: true,
        filterable: true,
        multiple: true,
      },
    });

    runtime.formValues.regGiftAmount = '25.5';
    runtime.formConfig?.handleValuesChange(runtime.formValues);
    await wrapper.vm.$nextTick();
    expect(wrapper.find('button').attributes('disabled')).toBeDefined();

    runtime.formValues.normalRegistrationCountryCodes = ['us', 'NG', 'Us'];
    runtime.formValues.regGiftAmount = '99999999999999999.99';
    runtime.formConfig?.handleValuesChange(runtime.formValues);
    await wrapper.vm.$nextTick();
    await wrapper.find('button').trigger('click');
    await flushPromises();

    expect(runtime.api.updateRegSetting).toHaveBeenCalledWith({
      normalRegistrationCountryCodes: ['NG', 'US'],
      regGiftAmount: '99999999999999999.99',
    });
    wrapper.unmount();
  });

  it('shows and submits the Customer Support save action for authorized users', async () => {
    const wrapper = mount(CustomerSupportPage, {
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

    expect(runtime.formConfig?.commonConfig).toEqual({
      componentProps: { class: 'w-full' },
      labelWidth: 160,
    });
    expect(
      runtime.formConfig?.schema.map(
        ({ fieldName }: { fieldName: string }) => fieldName,
      ),
    ).toContain('telegramBotLink');

    const button = wrapper
      .findAll('button')
      .find((candidate) => candidate.text().includes('page.rbacCommon.save'));
    expect(button).toBeDefined();
    expect(runtime.accessCodes).toContain('setting:customer-support:update');

    runtime.formValues.supportHours = 'Always open';
    runtime.formConfig?.handleValuesChange(runtime.formValues);
    await wrapper.vm.$nextTick();
    await button?.trigger('click');
    await flushPromises();

    expect(runtime.api.updateCustomerSupportSettings).toHaveBeenCalledWith({
      supportHours: 'Always open',
      telegramBotLink: 'https://t.me/QualitySupportBot',
      telegramChannelLink: 'https://t.me/channel',
      telegramSupportLink: 'https://t.me/support',
      thirdPartySupportScriptUrl: null,
    });
    wrapper.unmount();
  });

  it('maps log filters to exact values and RFC 3339 UTC instants', async () => {
    const wrapper = shallowMount(SettingLogPage);
    const query = runtime.gridConfig?.gridOptions.proxyConfig.ajax.query;

    await expect(
      query(
        { page: { currentPage: 2, pageSize: 20 } },
        {
          adminId: 7,
          createTimeRange: ['2026-08-01 08:00:00', '2026-09-01 08:00:00'],
          name: ' REG_GIFT_AMOUNT ',
        },
      ),
    ).resolves.toEqual({ list: [{ id: '1' }], total: 1 });

    expect(runtime.api.getSettingLogPage).toHaveBeenCalledWith({
      adminId: '7',
      createTimeFrom: new Date('2026-08-01T08:00:00').toISOString(),
      createTimeTo: new Date('2026-09-01T08:00:00').toISOString(),
      currentPage: 2,
      name: 'REG_GIFT_AMOUNT',
      pageSize: 20,
    });
    expect(
      runtime.gridConfig?.formOptions.schema.map(
        ({
          component,
          fieldName,
        }: {
          component?: string;
          fieldName: string;
        }) => [fieldName, component],
      ),
    ).toContainEqual(['createTimeRange', 'DateTimeRange']);
    expect(
      runtime.gridConfig?.formOptions.schema.map(
        ({
          component,
          fieldName,
        }: {
          component?: string;
          fieldName: string;
        }) => [fieldName, component],
      ),
    ).toContainEqual(['adminId', 'InputNumber']);
    wrapper.unmount();
  });

  it('protects unsaved Reg Setting changes during navigation', async () => {
    const wrapper = mount(RegSettingPage, {
      global: {
        directives: {
          access: () => undefined,
          loading: () => undefined,
        },
      },
    });
    await flushPromises();
    const leave = runtime.leaveGuard;
    expect(leave).toBeDefined();
    if (!leave) throw new Error('Route leave guard was not registered');

    expect(await leave()).toBe(true);
    runtime.formValues.regGiftAmount = '26.00';
    runtime.formConfig?.handleValuesChange(runtime.formValues);
    await wrapper.vm.$nextTick();

    runtime.messageBox.confirm.mockRejectedValueOnce(new Error('cancelled'));
    expect(await leave()).toBe(false);
    expect(runtime.messageBox.confirm).toHaveBeenCalledOnce();

    runtime.messageBox.confirm.mockResolvedValueOnce(undefined);
    expect(await leave()).toBe(true);
    wrapper.unmount();
  });
});
