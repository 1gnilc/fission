/* eslint-disable vue/one-component-per-file -- Inline stubs keep the Content grid workflow test self-contained. */
import type { Component } from 'vue';

import { mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import AnnouncementPage from '../announcement/index.vue';
import BannerPage from '../banner/index.vue';
import NewsPage from '../news/index.vue';

interface StatusColumn {
  cellRender?: {
    attrs?: {
      beforeChange?: (
        enabled: boolean,
        row: { id: string },
      ) => Promise<boolean>;
      canChange?: (enabled: boolean, row: { id: string }) => boolean;
    };
    name: string;
  };
  field: string;
  minWidth?: number;
  width?: number;
}

interface GridConfig {
  formOptions?: {
    schema: Array<{ component?: string; fieldName: string }>;
    submitOnChange: boolean;
  };
  gridOptions: {
    columns: StatusColumn[];
    proxyConfig: {
      ajax: {
        query: (
          context: { page: { currentPage: number; pageSize: number } },
          filters: Record<string, unknown>,
        ) => Promise<{ list: unknown[]; total: number }>;
      };
    };
  };
}

interface ContentAction {
  auth?: string;
  onClick?: () => Promise<void> | void;
  popConfirm?: { confirm: () => Promise<void>; title: string };
  text: string;
}

const runtime = vi.hoisted(() => ({
  accessBindings: [] as Array<{ allowed: boolean; code: string }>,
  actions: [] as ContentAction[],
  api: {
    disableAnnouncement: vi.fn(),
    disableBanner: vi.fn(),
    disableNews: vi.fn(),
    enableAnnouncement: vi.fn(),
    enableBanner: vi.fn(),
    enableNews: vi.fn(),
    getAnnouncementPage: vi.fn(),
    getBannerPage: vi.fn(),
    getNewsPage: vi.fn(),
    removeAnnouncement: vi.fn(),
    removeBanner: vi.fn(),
    removeNews: vi.fn(),
    setNewsViewCount: vi.fn(),
  },
  confirm: vi.fn(),
  grantedCodes: new Set<string>(),
  gridConfigs: [] as GridConfig[],
  prompt: vi.fn(),
  query: vi.fn(),
}));

vi.mock('#/adapter/vxe-table', async () => {
  const { defineComponent, h } = await import('vue');
  const Grid = defineComponent({
    setup(_props, { slots }) {
      const row = {
        scope: 'SPECIFIC_CUSTOMERS',
        id: '7',
        publishedAt: '2026-08-21T10:15:30Z',
        recipientCount: 2,
        variants: [
          { body: '<p>Body</p>', locale: 'en-US', title: 'English title' },
        ],
        viewCount: 12,
      };
      return () =>
        h('div', [
          slots['toolbar-tools']?.(),
          slots.scope?.({ row }),
          slots.recipientCount?.({ row }),
          slots.publishedAt?.({ row }),
          slots.action?.({ row }),
        ]);
    },
  });
  const Action = defineComponent({
    props: {
      actions: { default: () => [], type: Array },
      dropdownActions: { default: () => [], type: Array },
    },
    setup(props) {
      runtime.actions.push(
        ...[
          ...(props.actions as ContentAction[]),
          ...(props.dropdownActions as ContentAction[]),
        ].filter(
          (action) =>
            !action.auth || runtime.grantedCodes.has(String(action.auth)),
        ),
      );
      return () => null;
    },
  });
  return {
    VbenTableAction: Action,
    useVbenVxeGrid: (config: GridConfig) => {
      runtime.gridConfigs.push(config);
      return [Grid, { query: runtime.query }];
    },
  };
});

vi.mock('#/api/content', () => runtime.api);
vi.mock('#/locales', () => ({ $t: (key: string) => key }));
vi.mock('@vben/utils', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@vben/utils')>();
  return {
    ...actual,
    formatDateTime: (value: string) => `formatted:${value}`,
  };
});

vi.mock('@vben/access', () => ({
  useAccess: () => ({
    hasAccessByCodes: (codes: string[]) =>
      codes.some((code) => runtime.grantedCodes.has(code)),
  }),
}));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  const Page = defineComponent({
    setup(_props, { slots }) {
      return () => h('main', slots.default?.());
    },
  });
  const Empty = defineComponent({ render: () => null });
  const Button = defineComponent({
    setup(_props, { slots }) {
      return () => h('button', slots.default?.());
    },
  });
  const drawerApi = {
    open: vi.fn(),
    setData: vi.fn(),
  };
  drawerApi.open.mockReturnValue(drawerApi);
  drawerApi.setData.mockReturnValue(drawerApi);
  return {
    Page,
    VbenButton: Button,
    useVbenDrawer: () => [Empty, drawerApi],
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    ElImage: defineComponent({ render: () => null }),
    ElMessage: { success: vi.fn() },
    ElMessageBox: { confirm: runtime.confirm, prompt: runtime.prompt },
    ElTag: defineComponent({
      setup(_props, { slots }) {
        return () => h('span', slots.default?.());
      },
    }),
  };
});

vi.mock('../banner/components/form.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});
vi.mock('../news/components/form.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});
vi.mock('../announcement/components/form.vue', async () => {
  const { defineComponent } = await import('vue');
  return { default: defineComponent({ render: () => null }) };
});

function captureGrid(page: Component, permissions: string[]) {
  runtime.accessBindings.length = 0;
  runtime.actions.length = 0;
  runtime.grantedCodes = new Set(permissions);
  const wrapper = mount(page, {
    global: {
      directives: {
        access: {
          beforeMount(_element, binding) {
            const code = String(binding.value);
            runtime.accessBindings.push({
              allowed: runtime.grantedCodes.has(code),
              code,
            });
          },
        },
      },
    },
  });
  const config = runtime.gridConfigs.at(-1);
  wrapper.unmount();
  if (!config) throw new Error('Grid configuration not captured');
  return config;
}

function statusColumn(
  config: GridConfig,
): StatusColumn & { cellRender: NonNullable<StatusColumn['cellRender']> } {
  const column = config.gridOptions.columns.find(
    (candidate) => candidate.field === 'enabled',
  );
  if (!column?.cellRender) throw new Error('Status column is missing');
  return column as StatusColumn & {
    cellRender: NonNullable<StatusColumn['cellRender']>;
  };
}

function actionWithAuth(auth: string) {
  const action = runtime.actions.find((candidate) => candidate.auth === auth);
  if (!action) throw new Error(`Action ${auth} is missing`);
  return action;
}

describe('content management grid workflows', () => {
  beforeEach(() => {
    runtime.gridConfigs.length = 0;
    runtime.actions.length = 0;
    runtime.accessBindings.length = 0;
    vi.clearAllMocks();
    runtime.confirm.mockResolvedValue(undefined);
    runtime.prompt.mockResolvedValue({ value: '42' });
    runtime.query.mockResolvedValue(undefined);
    runtime.api.getAnnouncementPage.mockResolvedValue({
      list: [],
      totalCount: 0,
    });
    runtime.api.getBannerPage.mockResolvedValue({ list: [], totalCount: 0 });
    runtime.api.getNewsPage.mockResolvedValue({ list: [], totalCount: 0 });
    for (const [name, api] of Object.entries(runtime.api)) {
      if (!name.startsWith('get')) api.mockResolvedValue(undefined);
    }
  });

  it.each([
    [
      BannerPage,
      'content:banner',
      ['imageUrl', 'sort', 'enabled', 'createTime', 'operation'],
      ['content:banner:update', 'content:banner:remove'],
    ],
    [
      NewsPage,
      'content:news',
      [
        'coverImageUrl',
        'variants',
        'publicationTime',
        'viewCount',
        'enabled',
        'operation',
      ],
      ['content:news:update', 'content:news:view-count', 'content:news:remove'],
    ],
    [
      AnnouncementPage,
      'content:announcement',
      [
        'variants',
        'scope',
        'recipientCount',
        'publishedAt',
        'enabled',
        'createTime',
        'operation',
      ],
      ['content:announcement:update', 'content:announcement:remove'],
    ],
  ])(
    'exposes the confirmed columns and independently authorized actions',
    (page, prefix, fields, actionCodes) => {
      const permissions = [
        `${prefix}:create`,
        `${prefix}:enable`,
        `${prefix}:disable`,
        ...actionCodes,
      ];
      const config = captureGrid(page, permissions);

      expect(config.gridOptions.columns.map(({ field }) => field)).toEqual(
        fields,
      );
      expect(runtime.actions.map(({ auth }) => auth)).toEqual(actionCodes);
      expect(runtime.accessBindings).toContainEqual({
        allowed: true,
        code: `${prefix}:create`,
      });

      for (const actionCode of actionCodes) {
        captureGrid(page, [actionCode]);
        expect(runtime.actions.map(({ auth }) => auth)).toEqual([actionCode]);
        expect(runtime.accessBindings).toContainEqual({
          allowed: false,
          code: `${prefix}:create`,
        });
      }
    },
  );

  it('renders Announcement Scope and targeted recipient count without phone expansion', () => {
    runtime.grantedCodes = new Set();
    const wrapper = mount(AnnouncementPage, {
      global: { directives: { access: () => undefined } },
    });

    expect(wrapper.text()).toContain(
      'page.announcement.scopes.SPECIFIC_CUSTOMERS',
    );
    expect(wrapper.text()).toContain('2');
    expect(wrapper.text()).toContain('formatted:2026-08-21T10:15:30Z');
    expect(wrapper.text()).not.toContain('8012345678');
  });

  it('lets Banner content columns expand to fill the available width', () => {
    const columns = captureGrid(BannerPage, []).gridOptions.columns;
    const column = (field: string) =>
      columns.find((candidate) => candidate.field === field);

    expect(column('imageUrl')).toMatchObject({ minWidth: 240 });
    expect(column('sort')).toMatchObject({ minWidth: 180 });
    expect(column('createTime')).toMatchObject({ minWidth: 240 });
    expect(column('imageUrl')?.width).toBeUndefined();
    expect(column('sort')?.width).toBeUndefined();
    expect(column('createTime')?.width).toBeUndefined();
  });

  it('maps News filters, pagination, and UTC instants to the list request', async () => {
    runtime.api.getNewsPage.mockResolvedValueOnce({
      list: [{ id: '7' }],
      totalCount: 23,
    });
    const config = captureGrid(NewsPage, []);
    const query = config.gridOptions.proxyConfig.ajax.query;

    await expect(
      query(
        { page: { currentPage: 2, pageSize: 20 } },
        {
          enabled: false,
          publicationTimeRange: [
            '2026-08-01T10:15:30+08:00',
            '2026-08-02T10:15:30+08:00',
          ],
          title: '  launch  ',
        },
      ),
    ).resolves.toEqual({ list: [{ id: '7' }], total: 23 });
    expect(config.formOptions?.submitOnChange).toBe(false);
    expect(
      config.formOptions?.schema.map(({ fieldName }) => fieldName),
    ).toEqual(['title', 'enabled', 'publicationTimeRange']);
    expect(config.formOptions?.schema.at(-1)?.component).toBe('DateTimeRange');
    expect(runtime.api.getNewsPage).toHaveBeenCalledWith({
      currentPage: 2,
      enabled: false,
      pageSize: 20,
      publicationTimeFrom: '2026-08-01T02:15:30.000Z',
      publicationTimeTo: '2026-08-02T02:15:30.000Z',
      title: 'launch',
    });
  });

  it.each([
    [BannerPage, 'content:banner'],
    [NewsPage, 'content:news'],
    [AnnouncementPage, 'content:announcement'],
  ])('enforces enable and disable visibility independently', (page, prefix) => {
    const row = { id: '7' };
    let column = statusColumn(captureGrid(page, [`${prefix}:enable`]));
    expect(column.cellRender.name).toBe('CellSwitch');
    expect(column.cellRender.attrs?.canChange?.(true, row)).toBe(true);
    expect(column.cellRender.attrs?.canChange?.(false, row)).toBe(false);

    column = statusColumn(captureGrid(page, [`${prefix}:disable`]));
    expect(column.cellRender.attrs?.canChange?.(true, row)).toBe(false);
    expect(column.cellRender.attrs?.canChange?.(false, row)).toBe(true);

    column = statusColumn(captureGrid(page, []));
    expect(column.cellRender.name).toBe('CellTag');
    expect(column.cellRender.attrs?.beforeChange).toBeUndefined();
  });

  it.each([
    [BannerPage, 'content:banner', runtime.api.enableBanner],
    [NewsPage, 'content:news', runtime.api.enableNews],
    [AnnouncementPage, 'content:announcement', runtime.api.enableAnnouncement],
  ])(
    'rolls status back on cancellation or failure and permits retry',
    async (page, prefix, enable) => {
      const column = statusColumn(
        captureGrid(page, [`${prefix}:enable`, `${prefix}:disable`]),
      );
      const beforeChange = column.cellRender.attrs?.beforeChange;
      if (!beforeChange) throw new Error('Status transition hook is missing');
      const row = { id: '7' };

      runtime.confirm.mockRejectedValueOnce(new Error('cancelled'));
      await expect(beforeChange(true, row)).resolves.toBe(false);
      expect(enable).not.toHaveBeenCalled();

      enable.mockRejectedValueOnce(new Error('failed'));
      await expect(beforeChange(true, row)).resolves.toBe(false);
      await expect(beforeChange(true, row)).resolves.toBe(true);
      expect(enable).toHaveBeenCalledTimes(2);
      expect(runtime.query).toHaveBeenCalledTimes(
        page === AnnouncementPage ? 1 : 0,
      );
    },
  );

  it.each([
    [BannerPage, 'content:banner:remove', runtime.api.removeBanner],
    [NewsPage, 'content:news:remove', runtime.api.removeNews],
    [
      AnnouncementPage,
      'content:announcement:remove',
      runtime.api.removeAnnouncement,
    ],
  ])(
    'removes content only through its confirmed row action',
    async (page, permission, remove) => {
      captureGrid(page, [permission]);
      const action = actionWithAuth(permission);
      const popConfirm = action.popConfirm;
      if (!popConfirm) throw new Error('Remove confirmation is missing');

      expect(popConfirm.title).toMatch(/removeConfirm$/);
      await popConfirm.confirm();

      expect(remove).toHaveBeenCalledWith('7');
      expect(runtime.query).toHaveBeenCalledOnce();
    },
  );

  it('sets View Count through its dedicated prompt and permits retry', async () => {
    captureGrid(NewsPage, ['content:news:view-count']);
    const action = actionWithAuth('content:news:view-count');
    runtime.api.setNewsViewCount.mockRejectedValueOnce(new Error('failed'));

    await action.onClick?.();
    expect(runtime.query).not.toHaveBeenCalled();

    await action.onClick?.();
    expect(runtime.prompt).toHaveBeenCalledWith(
      'page.news.messages.viewCountPrompt',
      'page.news.messages.viewCountTitle',
      expect.objectContaining({ inputType: 'number', inputValue: 12 }),
    );
    expect(runtime.api.setNewsViewCount).toHaveBeenCalledTimes(2);
    expect(runtime.api.setNewsViewCount).toHaveBeenLastCalledWith('7', '42');
    expect(runtime.query).toHaveBeenCalledOnce();
  });
});
