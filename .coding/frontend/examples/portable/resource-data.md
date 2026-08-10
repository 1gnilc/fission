# 搜索和列元数据

该案例把搜索 Schema、列定义和值映射放在资源元数据文件，遵循 `BND-003`、`CON-001`、`CON-002`、`GRD-001` 至 `GRD-009`。

```ts
import type { FormSchema, GridColumn } from '@portable/contracts';
import type { CatalogItemApi } from './resource-api';

import { t } from '@portable/contracts';

interface CatalogItemFilters {
  name?: string;
  status?: CatalogItemApi.CatalogItem['status'];
}

export const statusTagTypes = {
  ACTIVE: 'success',
  INACTIVE: 'info',
} as const satisfies Record<
  CatalogItemApi.CatalogItem['status'],
  'info' | 'success'
>;

export function useGridFormSchema(): Array<FormSchema<CatalogItemFilters>> {
  return [
    {
      component: 'Input',
      fieldName: 'name',
      label: t('catalogItem.filters.name'),
    },
    {
      component: 'Select',
      fieldName: 'status',
      label: t('catalogItem.filters.status'),
    },
  ];
}

export function useColumns(): Array<GridColumn<CatalogItemApi.CatalogItem>> {
  return [
    {
      field: 'name',
      minWidth: 180,
      title: t('catalogItem.table.name'),
    },
    {
      field: 'status',
      slots: { default: 'status' },
      title: t('catalogItem.table.status'),
      width: 120,
    },
    {
      field: 'createTime',
      title: t('catalogItem.table.createTime'),
      width: 180,
    },
    {
      field: 'operation',
      slots: { default: 'action' },
      title: t('common.actions'),
      width: 160,
    },
  ];
}
```
