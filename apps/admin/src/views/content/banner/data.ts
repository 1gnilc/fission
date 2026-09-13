import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api/content';

import { $t } from '#/locales';

export function useColumns(
  onEnabledChange?: (
    enabled: boolean,
    row: ContentApi.Banner,
  ) => PromiseLike<boolean | undefined>,
  canChange?: (enabled: boolean, row: ContentApi.Banner) => boolean,
): VxeTableGridColumns<ContentApi.Banner> {
  return [
    {
      align: 'center',
      field: 'imageUrl',
      minWidth: 240,
      slots: { default: 'image' },
      title: $t('page.banner.table.image'),
    },
    {
      align: 'center',
      field: 'sort',
      minWidth: 180,
      title: $t('page.banner.table.sort'),
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onEnabledChange, canChange },
        name: onEnabledChange ? 'CellSwitch' : 'CellTag',
      },
      field: 'enabled',
      title: $t('page.banner.table.status'),
      width: 100,
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      minWidth: 240,
      title: $t('page.banner.table.createTime'),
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
