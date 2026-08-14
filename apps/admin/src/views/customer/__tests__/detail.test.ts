/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer workflow test self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CustomerDetailDrawer from '../modules/detail.vue';

const customer = {
  activeCity: 'Lagos',
  activeCountryCode: 'NG',
  activeIp: '203.0.113.2',
  activeRegion: 'Lagos',
  autoTier: false,
  balance: '120.00',
  createTime: '2026-08-13T09:00:00Z',
  currency: 'NGN' as const,
  depositTotal: '200.00',
  dialCode: '234',
  email: 'ada@example.test',
  id: '7',
  invitationCode: 'ADA7',
  nickname: 'Ada',
  online: true,
  paymentPasswordSet: true,
  phone: '8012345678',
  qualifiedCount: '3',
  referralTier: 'REGULAR' as const,
  regCity: 'Lagos',
  regCountryCode: 'NG',
  regIp: '203.0.113.1',
  regRegion: 'Lagos',
  status: true,
  withdrawTotal: '80.00',
};

const runtime = vi.hoisted(() => ({
  api: {
    enableCustomerAutomaticTier: vi.fn(),
    getCustomerInfo: vi.fn(),
    updateCustomerReferralTier: vi.fn(),
  },
  confirm: vi.fn(),
  drawerOptions: undefined as Record<string, any> | undefined,
  prompt: vi.fn(),
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Drawer = defineComponent({
    name: 'CustomerDetailDrawerStub',
    setup(_props, { slots }) {
      return () => h('section', slots.default?.());
    },
  });
  const VbenButton = defineComponent({
    name: 'VbenButton',
    setup(_props, { slots }) {
      return () => h('button', slots.default?.());
    },
  });
  return {
    VbenButton,
    useVbenDrawer: (options: Record<string, any>) => {
      runtime.drawerOptions = options;
      const api = {
        getData: vi.fn(() => ({ customerId: '7' })),
        setState: vi.fn(),
      };
      return [Drawer, api];
    },
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('@vben/utils', () => ({ formatDateTime: (value: string) => value }));

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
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
  return {
    ElAlert: container('ElAlert'),
    ElButton,
    ElDescriptions: container('ElDescriptions'),
    ElDescriptionsItem: container('ElDescriptionsItem'),
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm, prompt: runtime.prompt },
    ElTag: container('ElTag'),
  };
});

function actionButton(wrapper: ReturnType<typeof mount>, text: string) {
  const button = wrapper
    .findAll('button')
    .find((candidate) => candidate.text().includes(text));
  if (!button) throw new Error(`Missing action button: ${text}`);
  return button;
}

describe('customer referral tier detail actions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.api.getCustomerInfo.mockResolvedValue({ ...customer });
    runtime.api.updateCustomerReferralTier.mockResolvedValue(undefined);
    runtime.api.enableCustomerAutomaticTier.mockResolvedValue(undefined);
    runtime.prompt.mockResolvedValue({ value: ' gold ' });
    runtime.confirm.mockResolvedValue(undefined);
  });

  it('normalizes a manually selected tier and reloads the authoritative detail', async () => {
    const wrapper = mount(CustomerDetailDrawer, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await runtime.drawerOptions?.onOpenChange(true);
    await flushPromises();

    await actionButton(
      wrapper,
      'page.customer.actions.updateReferralTier',
    ).trigger('click');
    await flushPromises();

    expect(runtime.api.updateCustomerReferralTier).toHaveBeenCalledWith(
      '7',
      'GOLD',
    );
    expect(runtime.api.getCustomerInfo).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('enables automatic progression from the detail workflow after confirmation', async () => {
    const wrapper = mount(CustomerDetailDrawer, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await runtime.drawerOptions?.onOpenChange(true);
    await flushPromises();

    await actionButton(
      wrapper,
      'page.customer.actions.enableAutomaticTier',
    ).trigger('click');
    await flushPromises();

    expect(runtime.confirm).toHaveBeenCalledOnce();
    expect(runtime.api.enableCustomerAutomaticTier).toHaveBeenCalledWith('7');
    expect(runtime.api.getCustomerInfo).toHaveBeenCalledTimes(2);
    wrapper.unmount();
  });

  it('treats prompt and confirmation dismissal as cancellation', async () => {
    const wrapper = mount(CustomerDetailDrawer, {
      global: {
        directives: { access: () => undefined, loading: () => undefined },
      },
    });
    await runtime.drawerOptions?.onOpenChange(true);
    await flushPromises();

    runtime.prompt.mockRejectedValueOnce(new Error('cancelled'));
    await actionButton(
      wrapper,
      'page.customer.actions.updateReferralTier',
    ).trigger('click');
    await flushPromises();
    runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
    await actionButton(
      wrapper,
      'page.customer.actions.enableAutomaticTier',
    ).trigger('click');
    await flushPromises();

    expect(runtime.api.updateCustomerReferralTier).not.toHaveBeenCalled();
    expect(runtime.api.enableCustomerAutomaticTier).not.toHaveBeenCalled();
    wrapper.unmount();
  });
});
