/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer workflow test self-contained. */
import { shallowMount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import ReferralTierDrawer from '../components/referral-tier.vue';

const runtime = vi.hoisted(() => ({
  api: { updateCustomerReferralTier: vi.fn() },
  confirmClose: vi.fn(),
  drawerApi: {
    close: vi.fn(),
    getData: vi.fn(),
    lock: vi.fn(),
    setState: vi.fn(),
    unlock: vi.fn(),
  },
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

vi.mock('#/api/customer', () => ({
  CustomerApi: {
    ReferralTiers: ['REGULAR', 'GOLD', 'PLATINUM', 'DIAMOND'],
  },
  updateCustomerReferralTier: runtime.api.updateCustomerReferralTier,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/confirm-discard-changes', () => ({
  confirmDiscardChanges: runtime.confirmClose,
}));

vi.mock('#/adapter/form', async () => {
  const { defineComponent } = await import('vue');
  return {
    useVbenForm: (options: Record<string, any>) => {
      runtime.formOptions = options;
      return [defineComponent({ render: () => null }), runtime.formApi];
    },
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
vi.mock('element-plus', () => ({ ElMessage: { success: vi.fn() } }));

function drawerOptions() {
  if (!runtime.drawerOptions)
    throw new Error('Drawer options were not captured');
  return runtime.drawerOptions;
}

describe('customer referral tier selection', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.equal = true;
    runtime.formValues = { tier: 'REGULAR' };
    runtime.drawerApi.getData.mockReturnValue({
      customerId: '7',
      tier: 'REGULAR',
    });
    runtime.drawerApi.close.mockResolvedValue(undefined);
    runtime.formApi.getValues.mockImplementation(async () => ({
      ...runtime.formValues,
    }));
    runtime.formApi.reset.mockResolvedValue(undefined);
    runtime.formApi.setValues.mockImplementation(async (values) => {
      runtime.formValues = { ...values };
    });
    runtime.formApi.validate.mockResolvedValue({ valid: true });
    runtime.confirmClose.mockResolvedValue(true);
    runtime.api.updateCustomerReferralTier.mockResolvedValue(undefined);
  });

  it('offers each stable tier value through localized Select labels', () => {
    const wrapper = shallowMount(ReferralTierDrawer);
    const field = runtime.formOptions?.schema?.[0];

    expect(field.component).toBe('Select');
    expect(field.componentProps.options).toEqual([
      {
        label: 'page.referralTiers.REGULAR',
        value: 'REGULAR',
      },
      { label: 'page.referralTiers.GOLD', value: 'GOLD' },
      {
        label: 'page.referralTiers.PLATINUM',
        value: 'PLATINUM',
      },
      {
        label: 'page.referralTiers.DIAMOND',
        value: 'DIAMOND',
      },
    ]);
    wrapper.unmount();
  });

  it('submits the selected protocol value and unlocks for retry after failure', async () => {
    const wrapper = shallowMount(ReferralTierDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    expect(runtime.formValues).toEqual({ tier: 'REGULAR' });
    runtime.formValues = { tier: 'PLATINUM' };
    runtime.api.updateCustomerReferralTier.mockRejectedValueOnce(
      new Error('save failed'),
    );

    await expect(options.onConfirm()).rejects.toThrow('save failed');
    expect(runtime.drawerApi.unlock).toHaveBeenCalledOnce();
    expect(runtime.drawerApi.close).not.toHaveBeenCalled();

    await options.onConfirm();
    expect(runtime.api.updateCustomerReferralTier).toHaveBeenLastCalledWith(
      '7',
      'PLATINUM',
    );
    expect(runtime.drawerApi.close).toHaveBeenCalledOnce();
    expect(wrapper.emitted('success')).toHaveLength(1);
  });

  it('stops before submission when selection validation fails', async () => {
    const wrapper = shallowMount(ReferralTierDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);
    runtime.formApi.validate.mockResolvedValueOnce({ valid: false });

    await options.onConfirm();

    expect(runtime.drawerApi.lock).not.toHaveBeenCalled();
    expect(runtime.api.updateCustomerReferralTier).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('guards unsaved changes and skips the guard after save', async () => {
    const wrapper = shallowMount(ReferralTierDrawer);
    const options = drawerOptions();
    await options.onOpenChange(true);

    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(false);

    runtime.equal = false;
    runtime.confirmClose.mockResolvedValueOnce(false);
    await expect(options.onBeforeClose()).resolves.toBe(false);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

    runtime.confirmClose.mockResolvedValueOnce(true);
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).toHaveBeenLastCalledWith(true);

    runtime.formValues = { tier: 'DIAMOND' };
    await options.onConfirm();
    runtime.confirmClose.mockClear();
    await expect(options.onBeforeClose()).resolves.toBe(true);
    expect(runtime.confirmClose).not.toHaveBeenCalled();
    wrapper.unmount();
  });
});
