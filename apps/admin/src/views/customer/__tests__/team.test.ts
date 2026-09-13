import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import CustomerTeam from '../components/team.vue';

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
  api: { getCustomerTeamPage: vi.fn() },
  configs: [] as TeamGridConfig[],
}));

vi.mock('#/api/customer', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    useVbenVxeGrid: (config: TeamGridConfig) => {
      runtime.configs.push(config);
      return [
        defineComponent({
          setup(_props, { slots }) {
            return () => h('div', slots.phone?.({ row: {} }));
          },
        }),
        {},
      ];
    },
  };
});

describe('customer team grid', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.configs.length = 0;
    runtime.api.getCustomerTeamPage.mockResolvedValue({
      list: [{ id: '52' }],
      totalCount: 8,
    });
  });

  it('queries the selected team level and exposes L1 qualification only for L1', async () => {
    const levelOne = mount(CustomerTeam, {
      props: { customerId: '7', level: 1 },
    });
    const levelOneConfig = runtime.configs.at(-1);
    if (!levelOneConfig) throw new Error('L1 grid config is missing');

    await expect(
      levelOneConfig.gridOptions.proxyConfig.ajax.query({
        page: { currentPage: 2, pageSize: 20 },
      }),
    ).resolves.toEqual({ list: [{ id: '52' }], total: 8 });
    expect(runtime.api.getCustomerTeamPage).toHaveBeenCalledWith({
      currentPage: 2,
      customerId: '7',
      level: 1,
      pageSize: 20,
    });
    expect(
      levelOneConfig.gridOptions.columns.map(({ field }) => field),
    ).toContain('qualified');
    levelOne.unmount();

    const levelTwo = mount(CustomerTeam, {
      props: { customerId: '7', level: 2 },
    });
    const levelTwoConfig = runtime.configs.at(-1);
    if (!levelTwoConfig) throw new Error('L2 grid config is missing');
    expect(
      levelTwoConfig.gridOptions.columns.map(({ field }) => field),
    ).not.toContain('qualified');
    levelTwo.unmount();
  });
});
