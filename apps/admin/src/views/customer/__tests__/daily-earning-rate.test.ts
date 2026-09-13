/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer workflow test self-contained. */
import { mount, shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import DailyEarningRateDrawer from '../components/daily-earning-rate.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

const runtime = vi.hoisted(() => ({
  api: {
    getCustomerInfo: vi.fn(),
    updateCustomerDailyEarningRate: vi.fn(),
  },
  confirmClose: vi.fn(),
  drawerApi: {
    close: vi.fn(),
    getData: vi.fn(),
    lock: vi.fn(),
    setState: vi.fn(),
    unlock: vi.fn(),
  },
  drawerOptions: undefined as DrawerOptions | undefined,
  equal: true,
  formOptions: undefined as
    | undefined
    | { schema: Array<{ fieldName: string; help?: string; label?: string }> },
  formApi: {
    getValues: vi.fn(),
    reset: vi.fn(),
    setValues: vi.fn(),
    validate: vi.fn(),
  },
  formValues: {} as Record<string, unknown>,
  rateValidator: undefined as ((value: string) => boolean) | undefined,
}));

vi.mock('#/api/customer', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));
vi.mock('@vben/utils', () => ({ isEqual: vi.fn(() => runtime.equal) }));
vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    ElAlert: defineComponent({
      props: { title: { default: undefined, type: String } },
      setup(props) {
        return () =>
          h('aside', { 'data-test': 'daily-rate-help' }, props.title);
      },
    }),
    ElMessage: { success: vi.fn() },
  };
});
vi.mock('#/adapter/form', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    useVbenForm: (options: typeof runtime.formOptions) => {
      runtime.formOptions = options;
      return [
        defineComponent({
          render: () => h('form', { 'data-test': 'daily-rate-form' }),
        }),
        runtime.formApi,
      ];
    },
    z: {
      string: () => ({
        refine: (validator: (value: string) => boolean) => {
          runtime.rateValidator = validator;
          return {};
        },
      }),
    },
  };
});
vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    useVbenDrawer: (options: DrawerOptions) => {
      runtime.drawerOptions = options;
      return [
        defineComponent({
          setup(_props, { slots }) {
            return () => h('section', slots.default?.());
          },
        }),
        runtime.drawerApi,
      ];
    },
  };
});

function drawerOptions() {
  if (!runtime.drawerOptions)
    throw new Error('Drawer options were not captured');
  return runtime.drawerOptions;
}

describe('customer daily earning rate drawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.equal = true;
    runtime.formValues = {};
    runtime.drawerApi.getData.mockReturnValue({ customerId: '7' });
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.reset.mockImplementation(async () => {
      runtime.formValues = {};
    });
    runtime.formApi.setValues.mockImplementation(async (values) => {
      runtime.formValues = { ...values };
    });
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmClose.mockResolvedValue(true);
    runtime.api.getCustomerInfo.mockResolvedValue({
      dailyEarningRateOverride: null,
    });
    runtime.api.updateCustomerDailyEarningRate.mockResolvedValue(undefined);
  });

  it('shows the rate fallback explanation above the form', () => {
    const wrapper = mount(DailyEarningRateDrawer);
    const field = runtime.formOptions?.schema.find(
      ({ fieldName }) => fieldName === 'dailyEarningRateOverride',
    );

    expect(field).toMatchObject({
      label: 'page.customer.form.dailyEarningRate',
    });
    expect(field).not.toHaveProperty('help');
    expect(wrapper.get('[data-test="daily-rate-help"]').text()).toBe(
      'page.customer.form.dailyEarningRateHelp',
    );
    expect(wrapper.html().indexOf('daily-rate-help')).toBeLessThan(
      wrapper.html().indexOf('daily-rate-form'),
    );
    wrapper.unmount();
  });

  it.each([
    ['', true],
    ['0.01', true],
    ['100.00', true],
    ['0', false],
    ['100.01', false],
    ['1.001', false],
    ['01.00', false],
    ['１.00', false],
  ] as const)('validates the daily rate %s as %s', (value, expected) => {
    expect(runtime.rateValidator?.(value)).toBe(expected);
  });

  it('initializes null as an empty override and clears loading in finally', async () => {
    const wrapper = shallowMount(DailyEarningRateDrawer);

    await drawerOptions().onOpenChange(true);

    expect(runtime.formValues).toEqual({ dailyEarningRateOverride: '' });
    expect(runtime.drawerApi.setState).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({ loading: true }),
    );
    expect(runtime.drawerApi.setState).toHaveBeenLastCalledWith({
      loading: false,
    });
    wrapper.unmount();
  });

  it('retains the value, unlocks after failure, and retries successfully', async () => {
    const wrapper = shallowMount(DailyEarningRateDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = { dailyEarningRateOverride: '2.50' };
    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });
    await options.onConfirm();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();

    runtime.api.updateCustomerDailyEarningRate
      .mockRejectedValueOnce(new Error('save failed'))
      .mockResolvedValueOnce(undefined);

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.formValues).toEqual({ dailyEarningRateOverride: '2.50' });
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.updateCustomerDailyEarningRate).toHaveBeenLastCalledWith(
      '7',
      '2.50',
    );
    expect(runtime.drawerApi.unlock).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
    runtime.confirmClose.mockClear();
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).not.toHaveBeenCalled();
  });

  it('protects edits and resets stale data before a failed reopen', async () => {
    const wrapper = shallowMount(DailyEarningRateDrawer);
    const options = drawerOptions();
    runtime.api.getCustomerInfo.mockResolvedValueOnce({
      dailyEarningRateOverride: '3.00',
    });
    await options.onOpenChange(true);
    expect(runtime.formValues).toEqual({ dailyEarningRateOverride: '3.00' });

    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);

    runtime.equal = false;
    runtime.confirmClose.mockResolvedValueOnce(false);
    await expect(options.onBeforeClose()).resolves.toBe(false);
    runtime.confirmClose.mockResolvedValueOnce(true);
    await expect(options.onBeforeClose()).resolves.toBe(true);

    runtime.api.getCustomerInfo.mockRejectedValueOnce(new Error('load failed'));
    await expect(options.onOpenChange(true)).rejects.toThrow('load failed');
    expect(runtime.formValues).toEqual({ dailyEarningRateOverride: '' });
    expect(runtime.drawerApi.setState).toHaveBeenLastCalledWith({
      loading: false,
    });
    runtime.formValues = { dailyEarningRateOverride: '' };
    await options.onConfirm();
    expect(runtime.api.updateCustomerDailyEarningRate).not.toHaveBeenCalled();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    wrapper.unmount();
  });
});
