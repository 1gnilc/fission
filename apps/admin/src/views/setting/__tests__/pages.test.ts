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
  errorHandler: vi.fn(),
  validate: vi.fn(),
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
        defineComponent({
          name: 'SettingsForm',
          props: { commonConfig: { required: true, type: Object } },
          render: () => null,
        }),
        {
          getValues: vi.fn(async () => structuredClone(runtime.formValues)),
          setValues: vi.fn(async (values) => {
            runtime.formValues = { ...runtime.formValues, ...values };
          }),
          validate: runtime.validate,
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

vi.mock('#/api/setting', () => runtime.api);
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
      name: 'ElButton',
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
    runtime.validate.mockResolvedValue({ valid: true });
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
    });
    runtime.api.getSettingLogPage.mockResolvedValue({
      list: [{ id: '1' }],
      totalCount: 1,
    });
    runtime.api.updateRegSetting.mockResolvedValue(undefined);
    runtime.api.updateCustomerSupportSettings.mockResolvedValue(undefined);
    runtime.messageBox.confirm.mockResolvedValue(undefined);
  });

  it.each([
    {
      name: 'registration',
      page: RegSettingPage,
      update: runtime.api.updateRegSetting,
      field: 'regGiftAmount',
      value: '26.00',
    },
    {
      name: 'customer support',
      page: CustomerSupportPage,
      update: runtime.api.updateCustomerSupportSettings,
      field: 'supportHours',
      value: 'Always open',
    },
  ])(
    'locks $name during validation and saving, then restores editing after failure and retry',
    async ({ page, update, field, value }) => {
      const validation = Promise.withResolvers<{ valid: boolean }>();
      const request = Promise.withResolvers<undefined>();
      runtime.validate.mockReturnValueOnce(validation.promise);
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
      runtime.formValues[field] = value;
      runtime.formConfig?.handleValuesChange(runtime.formValues);
      await wrapper.vm.$nextTick();
      const save = wrapper.findComponent({ name: 'ElButton' });
      const form = wrapper.findComponent({ name: 'SettingsForm' });
      save.vm.$emit('click');
      await flushPromises();
      expect(form.props('commonConfig').disabled).toBe(true);
      expect(
        wrapper.get('.setting-page__form').attributes('data-loading'),
      ).toBe('true');
      expect(update).not.toHaveBeenCalled();
      save.vm.$emit('click');
      await flushPromises();
      expect(runtime.validate).toHaveBeenCalledOnce();

      validation.resolve({ valid: true });
      await flushPromises();
      expect(update).toHaveBeenCalledOnce();
      expect(update.mock.calls[0]?.[0][field]).toBe(value);
      expect(form.props('commonConfig').disabled).toBe(true);
      save.vm.$emit('click');
      await flushPromises();
      expect(update).toHaveBeenCalledOnce();

      request.reject(new Error('save failed'));
      await flushPromises();
      expect(runtime.errorHandler).toHaveBeenCalledOnce();
      expect(form.props('commonConfig').disabled).toBe(false);
      expect(
        wrapper.get('.setting-page__form').attributes('data-loading'),
      ).toBe('false');
      expect(runtime.formValues[field]).toBe(value);
      expect(wrapper.get('button').attributes('disabled')).toBeUndefined();
      await runtime.leaveGuard?.();
      expect(runtime.messageBox.confirm).toHaveBeenCalledOnce();

      await wrapper.get('button').trigger('click');
      await flushPromises();
      expect(update).toHaveBeenCalledTimes(2);
      expect(form.props('commonConfig').disabled).toBe(false);
      expect(wrapper.get('button').attributes('disabled')).toBeDefined();
      await runtime.leaveGuard?.();
      expect(runtime.messageBox.confirm).toHaveBeenCalledOnce();
      wrapper.unmount();
    },
  );

  it.each([RegSettingPage, CustomerSupportPage])(
    'unlocks the form when asynchronous validation fails',
    async (page) => {
      const validation = Promise.withResolvers<{ valid: boolean }>();
      runtime.validate.mockReturnValueOnce(validation.promise);
      const wrapper = mount(page, {
        global: {
          directives: { access: () => undefined, loading: () => undefined },
        },
      });
      await flushPromises();
      wrapper.findComponent({ name: 'ElButton' }).vm.$emit('click');
      await flushPromises();
      const form = wrapper.findComponent({ name: 'SettingsForm' });
      expect(form.props('commonConfig').disabled).toBe(true);
      validation.resolve({ valid: false });
      await flushPromises();
      expect(form.props('commonConfig').disabled).toBe(false);
      expect(runtime.api.updateRegSetting).not.toHaveBeenCalled();
      expect(runtime.api.updateCustomerSupportSettings).not.toHaveBeenCalled();
      wrapper.unmount();
    },
  );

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

    expect(
      wrapper.findComponent({ name: 'SettingsForm' }).props('commonConfig'),
    ).toEqual({
      disabled: false,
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
          adminId: '9223372036854775807',
          createTimeRange: ['2026-08-01 08:00:00', '2026-09-01 08:00:00'],
          name: ' REG_GIFT_AMOUNT ',
        },
      ),
    ).resolves.toEqual({ list: [{ id: '1' }], total: 1 });

    expect(runtime.api.getSettingLogPage).toHaveBeenCalledWith({
      adminId: '9223372036854775807',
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
    ).toContainEqual(['adminId', 'Input']);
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
