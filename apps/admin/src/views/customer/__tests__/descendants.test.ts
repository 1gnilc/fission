import { flushPromises, mount } from '@vue/test-utils';
import { createMemoryHistory, createRouter, RouterView } from 'vue-router';

import { getCurrentTimezone, setCurrentTimezone } from '@vben/utils';

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import CustomerDescendantPage from '../team-members/index.vue';
import CustomerDescendants from '../team-members/members.vue';

interface TeamGridConfig {
  gridOptions: {
    columns: Array<{ field: string }>;
    proxyConfig: {
      ajax: {
        query: (context: {
          page: { currentPage: number; pageSize: number };
        }) => Promise<{ list: unknown[]; total: number }>;
      };
    };
  };
}

const runtime = vi.hoisted(() => ({
  api: { getCustomerDescendantPage: vi.fn() },
  configs: new Array<TeamGridConfig>(),
  download: vi.fn(),
  member: {
    dialCode: '234',
    id: '52',
    phone: '8012345678',
    vipExperience: '0.00',
    vipLevel: 0,
  },
}));

vi.mock('#/api', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    Page: 'div',
    VbenButton: defineComponent({
      name: 'VbenButton',
      props: { disabled: Boolean, loading: Boolean },
      emits: ['click'],
      setup(props, { emit, slots }) {
        return () =>
          h(
            'button',
            { disabled: props.disabled, onClick: () => emit('click') },
            slots.default?.(),
          );
      },
    }),
  };
});
vi.mock('@vben/utils', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@vben/utils')>()),
  downloadFileFromBlob: runtime.download,
}));
vi.mock('@vben/icons', () => ({ IconifyIcon: 'span' }));
vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    useVbenVxeGrid: (config: TeamGridConfig) => {
      runtime.configs.push(config);
      return [
        defineComponent({
          setup(_props, { slots }) {
            return () =>
              h('div', [
                slots['toolbar-tools']?.(),
                slots.phone?.({ row: runtime.member }),
              ]);
          },
        }),
        {},
      ];
    },
  };
});

describe('customer team grid', () => {
  let previousTimezone: string;

  beforeEach(() => {
    previousTimezone = getCurrentTimezone();
    vi.clearAllMocks();
    runtime.configs.length = 0;
    runtime.api.getCustomerDescendantPage.mockResolvedValue({
      list: [runtime.member],
      totalCount: 8,
    });
  });

  afterEach(() => {
    vi.useRealTimers();
    setCurrentTimezone(previousTimezone);
  });

  it('queries the selected Customer with numeric pagination and all descendant columns', async () => {
    const wrapper = mount(CustomerDescendants, { props: { customerId: '7' } });
    const config = runtime.configs.at(-1);
    if (!config) throw new Error('Descendant grid config is missing');
    await expect(
      config.gridOptions.proxyConfig.ajax.query({
        page: { currentPage: 2, pageSize: 20 },
      }),
    ).resolves.toEqual({ list: [runtime.member], total: 8 });
    expect(runtime.api.getCustomerDescendantPage).toHaveBeenCalledWith({
      currentPage: 2,
      customerId: '7',
      pageSize: 20,
    });
    expect(config.gridOptions.columns.map(({ field }) => field)).toEqual([
      'depth',
      'phone',
      'referrerPhone',
      'vipLevel',
      'vipExperience',
      'balance',
      'computeWalletBalance',
      'computeEarningTotal',
      'depositTotal',
      'withdrawTotal',
      'activeTime',
      'realCustomer',
      'registrationTime',
    ]);
    wrapper.unmount();
  });

  it('downloads once with the export start time in the Admin timezone and restores loading', async () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-10-18T23:05:00Z'));
    setCurrentTimezone('Asia/Shanghai');
    let resolvePage: (page: { list: []; totalPage: number }) => void = () => {
      throw new Error('Export request has not started');
    };
    runtime.api.getCustomerDescendantPage.mockImplementationOnce(
      () => new Promise((resolve) => (resolvePage = resolve)),
    );
    const wrapper = mount(CustomerDescendants, { props: { customerId: '7' } });
    const button = wrapper.findComponent({ name: 'VbenButton' });
    button.vm.$emit('click');
    button.vm.$emit('click');
    await wrapper.vm.$nextTick();
    expect(button.props()).toMatchObject({ disabled: true, loading: true });
    expect(runtime.api.getCustomerDescendantPage).toHaveBeenCalledTimes(1);
    vi.setSystemTime(new Date('2026-10-19T00:06:00Z'));
    setCurrentTimezone('Africa/Lagos');
    resolvePage({ list: [], totalPage: 0 });
    await vi.waitFor(() => expect(runtime.download).toHaveBeenCalledTimes(1));
    expect(runtime.download).toHaveBeenCalledWith({
      fileName: 'page.customer.team.title_7_2026-10-19_070500.xlsx',
      source: expect.any(Blob),
    });
    expect(button.props()).toMatchObject({ disabled: false, loading: false });
    wrapper.unmount();
  });

  it('restores loading and propagates a failed export without a download', async () => {
    const failure = new Error('Export request failed');
    runtime.api.getCustomerDescendantPage.mockRejectedValueOnce(failure);
    const onError = vi.fn();
    const wrapper = mount(CustomerDescendants, {
      props: { customerId: '7' },
      global: { config: { errorHandler: onError } },
    });
    const button = wrapper.findComponent({ name: 'VbenButton' });
    button.vm.$emit('click');
    await flushPromises();
    expect(onError).toHaveBeenCalledWith(
      failure,
      expect.anything(),
      expect.any(String),
    );
    expect(button.props()).toMatchObject({ disabled: false, loading: false });
    expect(runtime.download).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('suppresses a completed download after the selected Customer view unmounts', async () => {
    let resolvePage: (page: { list: []; totalPage: number }) => void = () => {
      throw new Error('Export request has not started');
    };
    runtime.api.getCustomerDescendantPage.mockImplementationOnce(
      () => new Promise((resolve) => (resolvePage = resolve)),
    );
    const wrapper = mount(CustomerDescendants, { props: { customerId: '7' } });
    wrapper.findComponent({ name: 'VbenButton' }).vm.$emit('click');
    wrapper.unmount();
    resolvePage({ list: [], totalPage: 0 });
    await flushPromises();
    expect(runtime.download).not.toHaveBeenCalled();
  });

  it('recreates the grid when the same mounted route selects another Customer', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        {
          name: 'CustomerTeamMembers',
          path: '/customer/:customerId/team',
          component: CustomerDescendantPage,
        },
      ],
    });
    await router.push('/customer/7/team');
    const wrapper = mount(RouterView, { global: { plugins: [router] } });
    await flushPromises();
    await router.push('/customer/8/team');
    await flushPromises();
    expect(runtime.configs).toHaveLength(2);
    const config = runtime.configs.at(-1);
    if (!config) throw new Error('Descendant grid config is missing');
    await config.gridOptions.proxyConfig.ajax.query({
      page: { currentPage: 1, pageSize: 20 },
    });
    expect(runtime.api.getCustomerDescendantPage).toHaveBeenLastCalledWith({
      customerId: '8',
      currentPage: 1,
      pageSize: 20,
    });
    wrapper.unmount();
  });
});
