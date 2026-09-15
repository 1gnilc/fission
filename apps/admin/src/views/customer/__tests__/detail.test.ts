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
  dailyEarningRateOverride: '8.25',
  depositTotal: '200.00',
  everDeposited: true,
  dialCode: '234',
  directRegistrationCount: '8',
  email: 'ada@example.test',
  id: '7',
  invitationCode: 'ADA7',
  nickname: 'Ada',
  level1TeamCount: '8',
  level2TeamCount: '5',
  level3TeamCount: '3',
  online: true,
  paymentPasswordSet: true,
  phone: '8012345678',
  qualifiedCount: '3',
  realCustomer: false,
  countryAbnormal: false,
  referralTier: 'REGULAR' as const,
  regCity: 'Lagos',
  regCountryCode: 'NG',
  regIp: '203.0.113.1',
  regRegion: 'Lagos',
  status: true,
  withdrawTotal: '80.00',
};

const runtime = vi.hoisted(() => ({
  api: { getCustomerInfo: vi.fn() },
  drawerOptions: undefined as Record<string, any> | undefined,
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

vi.mock('../modules/team.vue', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    default: defineComponent({
      props: {
        customerId: { required: true, type: String },
        level: { required: true, type: Number },
      },
      setup(props) {
        return () => h('div', `team-${props.level}-${props.customerId}`);
      },
    }),
  };
});

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Drawer = defineComponent({
    setup(_props, { slots }) {
      return () => h('section', slots.default?.());
    },
  });
  const VbenButton = defineComponent({
    setup(_props, { slots }) {
      return () => h('button', slots.default?.());
    },
  });
  return {
    VbenButton,
    useVbenDrawer: (options: Record<string, any>) => {
      runtime.drawerOptions = options;
      return [
        Drawer,
        {
          getData: vi.fn(() => ({ customerId: '7' })),
          setState: vi.fn(),
        },
      ];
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
  const container = () =>
    defineComponent({
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    });
  const descriptionItem = defineComponent({
    props: { label: { default: '', type: String } },
    setup(props, { slots }) {
      return () => h('div', [props.label, slots.default?.()]);
    },
  });
  return {
    ElAlert: container(),
    ElButton: container(),
    ElDescriptions: container(),
    ElDescriptionsItem: descriptionItem,
    ElTabPane: container(),
    ElTabs: container(),
    ElTag: container(),
  };
});

describe('customer detail drawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.api.getCustomerInfo.mockResolvedValue({ ...customer });
  });

  it('keeps referral information read-only', async () => {
    const wrapper = mount(CustomerDetailDrawer, {
      global: { directives: { loading: () => undefined } },
    });
    await runtime.drawerOptions?.onOpenChange(true);
    await flushPromises();

    expect(wrapper.text()).toContain('page.referralTiers.REGULAR');
    expect(wrapper.text()).toContain('3');
    expect(wrapper.text()).toContain('8.25%');
    expect(wrapper.text()).toContain('page.customer.detail.realCustomer');
    expect(wrapper.text()).toContain('page.customer.realCustomer.false');
    expect(wrapper.text()).toContain('page.customer.detail.everDeposited');
    expect(wrapper.text()).toContain('page.customer.depositStatus.deposited');
    expect(wrapper.text()).toContain(
      'page.customer.detail.directRegistrationCount',
    );
    expect(wrapper.text()).toContain('8');
    expect(wrapper.text()).not.toContain('team-1-7');
    expect(wrapper.text()).not.toContain('team-2-7');
    expect(wrapper.text()).not.toContain('team-3-7');
    expect(wrapper.text()).not.toContain('page.customer.detail.sections.team');
    expect(wrapper.text()).not.toContain(
      'page.customer.actions.updateReferralTier',
    );
    expect(wrapper.text()).not.toContain(
      'page.customer.actions.enableAutomaticTier',
    );
    expect(runtime.api.getCustomerInfo).toHaveBeenCalledWith('7');
    wrapper.unmount();
  });
});
