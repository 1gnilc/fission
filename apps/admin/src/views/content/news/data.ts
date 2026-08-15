import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api';

import { $t } from '#/locales';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Input',
      fieldName: 'title',
      label: $t('page.news.filters.title'),
    },
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          { label: $t('page.rbacCommon.enabled'), value: true },
          { label: $t('page.rbacCommon.disabled'), value: false },
        ],
      },
      fieldName: 'enabled',
      label: $t('page.news.filters.status'),
    },
    {
      component: 'DatePicker',
      componentProps: {
        clearable: true,
        format: 'YYYY-MM-DD HH:mm:ss',
        type: 'datetime',
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
      },
      fieldName: 'publicationTimeFrom',
      label: $t('page.news.filters.from'),
    },
    {
      component: 'DatePicker',
      componentProps: {
        clearable: true,
        format: 'YYYY-MM-DD HH:mm:ss',
        type: 'datetime',
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
      },
      fieldName: 'publicationTimeTo',
      label: $t('page.news.filters.to'),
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
      title: $t('page.news.table.cover'),
      width: 100,
    },
    {
      field: 'variants',
      minWidth: 240,
      slots: { default: 'title' },
      title: $t('page.news.table.title'),
    },
    {
      field: 'publicationTime',
      formatter: 'formatDateTime',
      title: $t('page.news.table.publicationTime'),
      width: 180,
    },
    {
      align: 'right',
      field: 'viewCount',
      title: $t('page.news.table.viewCount'),
      width: 120,
    },
    {
      align: 'center',
      cellRender: {
        attrs: { beforeChange: onEnabledChange, canChange },
        name: onEnabledChange ? 'CellSwitch' : 'CellTag',
      },
      field: 'enabled',
      title: $t('page.news.table.status'),
      width: 100,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 210,
    },
  ];
}
