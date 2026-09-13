/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer workflow test self-contained. */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import BalanceDrawer from '../components/balance.vue';

const runtime = vi.hoisted(() => ({
  api: {
    addCustomerBalance: vi.fn(),
    deductCustomerBalance: vi.fn(),
  },
  confirm: vi.fn(),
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
  equal: true,
  formApi: {
    getValues: vi.fn(),
    reset: vi.fn(),
    setValues: vi.fn(),
    validate: vi.fn(),
  },
  formOptions: undefined as Record<string, any> | undefined,
  formValues: {} as Record<string, unknown>,
}));

vi.mock('#/api/customer', () => runtime.api);
vi.mock('#/locales', () => ({
  $t: (key: string, params?: Record<string, unknown>) =>
    params ? `${key}:${JSON.stringify(params)}` : key,
}));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const { z } =
    await vi.importActual<typeof import('@vben/common-ui')>('@vben/common-ui');
  return {
    useVbenForm: (options: Record<string, any>) => {
      runtime.formOptions = options;
      return [defineComponent({ render: () => null }), runtime.formApi];
    },
    z,
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent } = await import('vue');
  return {
    useVbenDrawer: (options: Record<string, any>) => {
      runtime.drawerOptions = options;
      return [defineComponent({ render: () => null }), runtime.drawerApi];
    },
  };
});

vi.mock('@vben/utils', () => ({ isEqual: vi.fn(() => runtime.equal) }));
vi.mock('element-plus', () => ({
  ElMessage: { success: vi.fn() },
}));

function drawerOptions() {
  if (!runtime.drawerOptions)
    throw new Error('Drawer options were not captured');
  return runtime.drawerOptions;
}

describe('customer balance adjustment', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.drawerData = {
      customerId: '7',
      customerName: 'Ada',
      operation: 'ADD',
    };
    runtime.equal = true;
    runtime.formValues = { amount: '0.00' };
    document.documentElement.lang = 'en-US';
    runtime.drawerApi.getData.mockImplementation(() => runtime.drawerData);
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.reset.mockResolvedValue(undefined);
    runtime.formApi.setValues.mockImplementation(async (values) => {
      runtime.formValues = { ...values };
    });
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirm.mockResolvedValue(undefined);
    runtime.confirmClose.mockResolvedValue(true);
    runtime.api.addCustomerBalance.mockResolvedValue(undefined);
    runtime.api.deductCustomerBalance.mockResolvedValue(undefined);
  });

  it('requires a positive balance with at most two effective decimal places', () => {
    const wrapper = shallowMount(BalanceDrawer);
    const field = runtime.formOptions?.schema?.[0];

    expect(field.component).toBe('Input');
    for (const value of ['25.50', '25.50000', '99999999999999999.99']) {
      expect(field.rules.safeParse(value).success).toBe(true);
    }
    for (const value of ['0.00', '25.501', '25.50100', '100000000000000000']) {
      const result = field.rules.safeParse(value);
      expect(result.success).toBe(false);
      expect(result.error.issues[0].message).toBe(
        'page.customer.validation.balanceAmount',
      );
    }
    wrapper.unmount();
  });

  it('records an addition directly from the Drawer confirmation action', async () => {
    const wrapper = shallowMount(BalanceDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = { amount: '25.50' };

    await options.onConfirm();

    expect(runtime.confirm).not.toHaveBeenCalled();
    expect(runtime.api.addCustomerBalance).toHaveBeenCalledWith({
      amount: '25.50',
      customerId: '7',
    });
    expect(runtime.api.deductCustomerBalance).not.toHaveBeenCalled();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('keeps a failed deduction available for retry and always unlocks', async () => {
    runtime.drawerData = {
      customerId: '7',
      customerName: 'Ada',
      operation: 'DEDUCT',
    };
    const wrapper = shallowMount(BalanceDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = { amount: '5.25' };
    runtime.api.deductCustomerBalance.mockRejectedValueOnce(
      new Error('save failed'),
    );

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.deductCustomerBalance).toHaveBeenLastCalledWith({
      amount: '5.25',
      customerId: '7',
    });
    expect(runtime.drawerApi.unlock).toHaveBeenCalledTimes(2);
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('stops on validation failure', async () => {
    const wrapper = shallowMount(BalanceDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = { amount: '5.25' };

    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });
    await options.onConfirm();
    expect(runtime.confirm).not.toHaveBeenCalled();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.addCustomerBalance).not.toHaveBeenCalled();
    expect(runtime.api.deductCustomerBalance).not.toHaveBeenCalled();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('guards unsaved changes and skips the guard after save', async () => {
    const wrapper = shallowMount(BalanceDrawer);
    const options = drawerOptions();
    runtime.formValues = { amount: '25.00' };
    await options.onOpenChange(true);
    expect(runtime.formValues).toEqual({ amount: '0.00' });
    expect(runtime.formApi.setValues).toHaveBeenCalledWith(
      { amount: '0.00' },
      false,
    );

    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);

    runtime.equal = false;
    runtime.confirmClose.mockResolvedValueOnce(false);
    await expect(options.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

    runtime.confirmClose.mockResolvedValueOnce(true);
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

    runtime.formValues = { amount: '1.00' };
    await options.onConfirm();
    runtime.confirmClose.mockClear();
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).not.toHaveBeenCalled();
    wrapper.unmount();
  });
});
