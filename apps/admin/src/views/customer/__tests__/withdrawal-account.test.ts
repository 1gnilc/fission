/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer workflow test self-contained. */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import WithdrawalAccountDrawer from '../modules/withdrawal-account.vue';

interface DrawerOptions {
  onBeforeClose: () => Promise<boolean>;
  onConfirm: () => Promise<void>;
  onOpenChange: (open: boolean) => Promise<void>;
}

const SAVED_ACCOUNT = {
  accountHolder: 'Amina Bello',
  accountNumber: 'AB1234',
  dialCode: '234',
  phone: '8098765432',
  available: true,
  bankName: 'Example Bank',
  id: '9',
  paymentBankId: '44',
};

const runtime = vi.hoisted(() => ({
  api: {
    getCustomerWithdrawalAccount: vi.fn(),
    getPaymentBanks: vi.fn(),
    saveCustomerWithdrawalAccount: vi.fn(),
  },
  confirmClose: vi.fn(),
  drawerApi: {
    getData: vi.fn(),
    lock: vi.fn(),
    setState: vi.fn(),
    unlock: vi.fn(),
  },
  drawerOptions: undefined as DrawerOptions | undefined,
  equal: true,
  formApi: {
    getValues: vi.fn(),
    reset: vi.fn(),
    setValues: vi.fn(),
    updateSchema: vi.fn(),
    validate: vi.fn(),
  },
  formValues: {} as Record<string, unknown>,
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/views/system/components/dirty', () => ({
  confirmDrawerClose: runtime.confirmClose,
}));
vi.mock('@vben/utils', () => ({ isEqual: vi.fn(() => runtime.equal) }));
vi.mock('element-plus', () => ({ ElMessage: { success: vi.fn() } }));
vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const stringRule = { refine: () => ({}), regex: () => ({}) };
  return {
    useVbenForm: () => [
      defineComponent({ render: () => null }),
      runtime.formApi,
    ],
    z: { string: () => stringRule },
  };
});
vi.mock('@vben/common-ui', async () => {
  const { defineComponent } = await import('vue');
  return {
    useVbenDrawer: (options: DrawerOptions) => {
      runtime.drawerOptions = options;
      return [defineComponent({ render: () => null }), runtime.drawerApi];
    },
  };
});

function drawerOptions() {
  if (!runtime.drawerOptions)
    throw new Error('Drawer options were not captured');
  return runtime.drawerOptions;
}

describe('customer withdrawal account drawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.equal = true;
    runtime.formValues = {};
    runtime.drawerApi.getData.mockReturnValue({ customerId: '7' });
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.reset.mockImplementation(async () => {
      runtime.formValues = {};
    });
    runtime.formApi.setValues.mockImplementation(async (values) => {
      runtime.formValues = { ...values };
    });
    runtime.formApi.updateSchema.mockResolvedValue(undefined);
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmClose.mockResolvedValue(true);
    runtime.api.getCustomerWithdrawalAccount.mockResolvedValue(SAVED_ACCOUNT);
    runtime.api.getPaymentBanks.mockResolvedValue([
      {
        enabled: true,
        id: '44',
        name: 'Example Bank',
        providerBankCodes: [{ bankCode: 'EXAMPLE', provider: 'nekpay' }],
        symbol: 'EXAMPLEBANK',
      },
    ]);
    runtime.api.saveCustomerWithdrawalAccount.mockResolvedValue(SAVED_ACCOUNT);
  });

  it('loads the one account and enabled Payment Bank options', async () => {
    const wrapper = shallowMount(WithdrawalAccountDrawer);

    await drawerOptions().onOpenChange(true);

    expect(runtime.formValues).toEqual({
      accountHolder: 'Amina Bello',
      accountNumber: 'AB1234',
      dialCode: '234',
      phone: '8098765432',
      paymentBankId: '44',
    });
    expect(runtime.formApi.updateSchema).toHaveBeenLastCalledWith([
      {
        componentProps: {
          clearable: true,
          filterable: true,
          options: [{ label: 'Example Bank', value: '44' }],
        },
        fieldName: 'paymentBankId',
      },
    ]);
    expect(runtime.drawerApi.setState).toHaveBeenLastCalledWith({
      loading: false,
    });
    wrapper.unmount();
  });

  it('retains input after failure, retries, and displays the returned account', async () => {
    const wrapper = shallowMount(WithdrawalAccountDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formValues = {
      accountHolder: 'Ada Updated',
      accountNumber: 'NEW123',
      dialCode: '234',
      phone: '8098765432',
      paymentBankId: '44',
    };
    runtime.api.saveCustomerWithdrawalAccount
      .mockRejectedValueOnce(new Error('save failed'))
      .mockResolvedValueOnce({
        ...SAVED_ACCOUNT,
        accountHolder: 'Ada Canonical',
        accountNumber: 'NEW123',
        dialCode: '234',
        phone: '8098765432',
      });

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.formValues).toMatchObject({ accountHolder: 'Ada Updated' });
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toBeUndefined();

    await options.onConfirm();
    expect(runtime.api.saveCustomerWithdrawalAccount).toHaveBeenLastCalledWith({
      accountHolder: 'Ada Updated',
      accountNumber: 'NEW123',
      dialCode: '234',
      phone: '8098765432',
      customerId: '7',
      paymentBankId: '44',
    });
    expect(runtime.formValues).toEqual({
      accountHolder: 'Ada Canonical',
      accountNumber: 'NEW123',
      dialCode: '234',
      phone: '8098765432',
      paymentBankId: '44',
    });
    expect(runtime.drawerApi.unlock).toHaveBeenCalledTimes(2);
    expect(wrapper.emitted('success')).toHaveLength(1);
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);
  });

  it('stops invalid saves and clears stale values before a failed reopen', async () => {
    const wrapper = shallowMount(WithdrawalAccountDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);
    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });

    await options.onConfirm();
    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();

    runtime.equal = false;
    runtime.confirmClose.mockResolvedValueOnce(false);
    await expect(options.onBeforeClose()).resolves.toBe(false);
    runtime.confirmClose.mockResolvedValueOnce(true);
    await expect(options.onBeforeClose()).resolves.toBe(true);

    runtime.api.getCustomerWithdrawalAccount.mockRejectedValueOnce(
      new Error('load failed'),
    );
    await expect(options.onOpenChange(true)).rejects.toThrow('load failed');
    expect(runtime.formValues).toEqual({
      accountHolder: '',
      accountNumber: '',
      dialCode: '234',
      phone: '',
      paymentBankId: undefined,
    });
    expect(runtime.drawerApi.setState).toHaveBeenLastCalledWith({
      loading: false,
    });
    wrapper.unmount();
  });
});
