import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api/content';

import { $t } from '#/locales';

export function useColumns(
  onEnabledChange?: (
    enabled: boolean,
    row: ContentApi.Announcement,
  ) => PromiseLike<boolean | undefined>,
  canChange?: (enabled: boolean, row: ContentApi.Announcement) => boolean,
): VxeTableGridColumns<ContentApi.Announcement> {
  return [
    {
      field: 'variants',
      minWidth: 280,
      slots: { default: 'title' },
      title: $t('page.announcement.table.title'),
    },
    {
      field: 'scope',
      slots: { default: 'scope' },
      title: $t('page.announcement.table.scope'),
      width: 180,
    },
    {
      align: 'center',
      field: 'recipientCount',
      slots: { default: 'recipientCount' },
      title: $t('page.announcement.table.recipientCount'),
      width: 140,
    },
    {
      field: 'publishedAt',
      slots: { default: 'publishedAt' },
      title: $t('page.announcement.table.publishedAt'),
      width: 180,
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onEnabledChange, canChange },
        name: onEnabledChange ? 'CellSwitch' : 'CellTag',
      },
      field: 'enabled',
      title: $t('page.announcement.table.status'),
      width: 100,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.announcement.table.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 150,
    },
  ];
}
