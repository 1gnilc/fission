/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer behavior test self-contained. */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import PasswordDrawer from '../components/password.vue';
import { isValidCustomerPassword } from '../validation';

const runtime = vi.hoisted(() => ({
  api: { replaceCustomerPassword: vi.fn() },
  drawerOptions: undefined as Record<string, any> | undefined,
  formValues: { confirmPassword: '', newPassword: '' },
  setValues: vi.fn(),
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  const chain: Record<string, any> = {};
  chain.max = vi.fn(() => chain);
  chain.min = vi.fn(() => chain);
  chain.refine = vi.fn(() => chain);
  return {
    useVbenForm: () => [
      defineComponent({ render: () => null }),
      {
        getValues: vi.fn(async () => ({ ...runtime.formValues })),
        reset: vi.fn(),
        setValues: runtime.setValues.mockImplementation(async (values) => {
          runtime.formValues = { ...runtime.formValues, ...values };
        }),
        validate: vi.fn(async () => ({ valid: true })),
      },
    ],
    z: { string: () => chain },
  };
});

vi.mock('#/api/customer', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent } = await import('vue');
  const Empty = defineComponent({ render: () => null });
  return {
    useVbenDrawer: (options: Record<string, any>) => {
      runtime.drawerOptions = options;
      const api: Record<string, any> = {
        close: vi.fn(),
        getData: vi.fn(() => ({ customerId: '7' })),
        lock: vi.fn(),
        setState: vi.fn(),
        unlock: vi.fn(),
      };
      return [Empty, api];
    },
  };
});

vi.mock('element-plus', () => ({
  ElMessage: { error: vi.fn(), success: vi.fn() },
}));

describe('customer credential drawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.formValues = {
      confirmPassword: 'Replaced#456',
      newPassword: 'Replaced#456',
    };
    runtime.api.replaceCustomerPassword.mockRejectedValue(
      new Error('connection lost'),
    );
  });

  it('sends only Customer identity and keeps secrets available for retry on failure', async () => {
    const wrapper = shallowMount(PasswordDrawer);

    await expect(runtime.drawerOptions?.onConfirm()).rejects.toThrow(
      'connection lost',
    );

    expect(runtime.api.replaceCustomerPassword).toHaveBeenCalledWith(
      '7',
      'Replaced#456',
    );
    expect(runtime.formValues).toEqual({
      confirmPassword: 'Replaced#456',
      newPassword: 'Replaced#456',
    });
    wrapper.unmount();
  });

  it('matches the backend Unicode code-point password rule', () => {
    expect(isValidCustomerPassword('Ää12345#')).toBe(true);
    expect(isValidCustomerPassword(`A1#${'😀'.repeat(61)}`)).toBe(true);
    expect(isValidCustomerPassword(`A1#${'😀'.repeat(62)}`)).toBe(false);
    expect(isValidCustomerPassword('ÄÄ123456')).toBe(false);
    expect(isValidCustomerPassword('Ää1234 #')).toBe(false);
  });
});
