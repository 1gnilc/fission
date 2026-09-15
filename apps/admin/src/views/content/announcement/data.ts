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
      title: $t('announcement.table.title'),
    },
    {
      field: 'scope',
      slots: { default: 'scope' },
      title: $t('announcement.table.scope'),
      width: 180,
    },
    {
      align: 'center',
      field: 'recipientCount',
      slots: { default: 'recipientCount' },
      title: $t('announcement.table.recipientCount'),
      width: 140,
    },
    {
      field: 'publishedAt',
      slots: { default: 'publishedAt' },
      title: $t('announcement.table.publishedAt'),
      width: 180,
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onEnabledChange, canChange },
        name: onEnabledChange ? 'CellSwitch' : 'CellTag',
      },
      field: 'enabled',
      title: $t('announcement.table.status'),
      width: 100,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('announcement.table.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('rbacCommon.actions'),
      width: 150,
    },
  ];
}
