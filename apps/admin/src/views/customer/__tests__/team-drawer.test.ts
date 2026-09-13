/* eslint-disable vue/one-component-per-file -- Inline stubs keep the drawer workflow test self-contained. */
import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CustomerTeamDrawer from '../components/team-drawer.vue';

const customer = {
  autoTier: false,
  directRegistrationCount: '8',
  id: '7',
  invitationCode: 'ADA7',
  level1EverDepositedCustomerCount: '4',
  level1TeamCount: '8',
  level2EverDepositedCustomerCount: '2',
  level2TeamCount: '5',
  level3EverDepositedCustomerCount: '1',
  level3TeamCount: '3',
  qualifiedCount: '3',
  referralTier: 'REGULAR' as const,
};

const runtime = vi.hoisted(() => ({
  api: { getCustomerInfo: vi.fn(), getCustomerTeamInfo: vi.fn() },
  drawerOptions: undefined as Record<string, any> | undefined,
}));

vi.mock('#/api/customer', () => runtime.api);
vi.mock('#/locales', () => ({
  $t: (key: string, params?: Record<string, string>) =>
    params
      ? `${key}:${params.teamCount}/${params.everDepositedCustomerCount}`
      : key,
}));

vi.mock('../components/team.vue', async () => {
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

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const container = () =>
    defineComponent({
      setup(_props, { slots }) {
        return () => h('div', slots.default?.());
      },
    });
  const tabPane = defineComponent({
    props: { label: { default: '', type: String } },
    setup(props, { slots }) {
      return () => h('div', [props.label, slots.default?.()]);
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
    ElDescriptions: container(),
    ElDescriptionsItem: descriptionItem,
    ElTabPane: tabPane,
    ElTabs: container(),
  };
});

describe('customer team drawer', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.api.getCustomerTeamInfo.mockResolvedValue({ ...customer });
  });

  it('loads the selected Customer referral summary and all three team levels', async () => {
    const wrapper = mount(CustomerTeamDrawer, {
      global: { directives: { loading: () => undefined } },
    });

    await runtime.drawerOptions?.onOpenChange(true);
    await flushPromises();

    expect(runtime.api.getCustomerTeamInfo).toHaveBeenCalledWith('7');
    expect(runtime.api.getCustomerInfo).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('page.customer.detail.invitationCode');
    expect(wrapper.text()).toContain('ADA7');
    expect(wrapper.text()).toContain('page.referralTiers.REGULAR');
    expect(wrapper.text()).toContain(
      'page.customer.detail.directRegistrationCount',
    );
    expect(wrapper.text()).toContain('team-1-7');
    expect(wrapper.text()).toContain('team-2-7');
    expect(wrapper.text()).toContain('team-3-7');
    expect(wrapper.text()).toContain('page.customer.team.level1:8/4');
    expect(wrapper.text()).toContain('page.customer.team.level2:5/2');
    expect(wrapper.text()).toContain('page.customer.team.level3:3/1');
    expect(wrapper.text()).toContain('page.customer.team.countHint');
    wrapper.unmount();
  });
});
