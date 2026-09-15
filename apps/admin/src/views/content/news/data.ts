import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api/content';

import { $t } from '#/locales';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'title',
      label: $t('news.filters.title'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('rbacCommon.enabled'), value: true },
          { label: $t('rbacCommon.disabled'), value: false },
        ],
      },
      fieldName: 'enabled',
      label: $t('news.filters.status'),
    },
    {
      component: 'DateTimeRange',
      componentProps: {
        clearable: true,
        endPlaceholder: $t('news.filters.to'),
        startPlaceholder: $t('news.filters.from'),
      },
      fieldName: 'publicationTimeRange',
      label: $t('news.table.publicationTime'),
    },
  ];
}

export function useColumns(
  onEnabledChange?: (
    enabled: boolean,
    row: ContentApi.News,
  ) => PromiseLike<boolean | undefined>,
  canChange?: (enabled: boolean, row: ContentApi.News) => boolean,
): VxeTableGridColumns<ContentApi.News> {
  return [
    {
      align: 'center',
      field: 'coverImageUrl',
      slots: { default: 'cover' },
      title: $t('news.table.cover'),
      width: 100,
    },
    {
      field: 'variants',
      minWidth: 240,
      slots: { default: 'title' },
      title: $t('news.table.title'),
    },
    {
      field: 'publicationTime',
      formatter: 'formatDateTime',
      title: $t('news.table.publicationTime'),
      width: 180,
    },
    {
      align: 'right',
      field: 'viewCount',
      title: $t('news.table.viewCount'),
      width: 120,
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onEnabledChange, canChange },
        name: onEnabledChange ? 'CellSwitch' : 'CellTag',
      },
      field: 'enabled',
      title: $t('news.table.status'),
      width: 100,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('rbacCommon.actions'),
      width: 210,
    },
  ];
}
