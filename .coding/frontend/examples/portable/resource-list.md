# 资源列表页

该案例展示页面如何保持编排职责，并显式适配分页结果，遵循 `BND-001`、`PAG-001` 至 `PAG-003`、`API-009`、`API-011`、`API-017`。

```vue
<script setup lang="ts">
import type { CatalogItemApi } from './resource-api';
import type { CatalogItemDrawerData } from './resource-form-drawer';

import {
  confirmAction,
  notify,
  t,
  useDrawer,
  useGrid,
} from '@portable/contracts';
import { getCatalogItemPage, removeCatalogItem } from './resource-api';
import { useColumns } from './resource-data';

const [FormDrawer, formDrawerApi] = useDrawer<CatalogItemDrawerData>({});

const [Grid, gridApi] = useGrid<CatalogItemApi.CatalogItem>({
  columns: useColumns(),
  keyField: 'id',
  async query({ page }, filters) {
    const result = await getCatalogItemPage({
      currentPage: page.currentPage,
      pageSize: page.pageSize,
      name: typeof filters.name === 'string' ? filters.name : undefined,
      status:
        filters.status === 'ACTIVE' || filters.status === 'INACTIVE'
          ? filters.status
          : undefined,
    });
    return { list: result.list, total: result.totalCount };
  },
});

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: CatalogItemApi.CatalogItem) {
  formDrawerApi.setData({ row }).open();
}

async function onDelete(row: CatalogItemApi.CatalogItem) {
  try {
    await confirmAction(
      t('catalogItem.messages.removeConfirm', { name: row.name }),
      t('catalogItem.messages.removeTitle'),
    );
  } catch {
    return;
  }
  await removeCatalogItem(row.id);
  notify.success(t('catalogItem.messages.removeSuccess'));
  await gridApi.query();
}

function refresh() {
  void gridApi.query();
}
</script>

<template>
  <Page>
    <FormDrawer @success="refresh" />
    <Grid :table-title="t('catalogItem.title')">
      <template #toolbar-tools>
        <Button @click="onCreate">
          {{ t('catalogItem.actions.create') }}
        </Button>
      </template>

      <template #status="{ row }">
        <StatusTag :status="row.status" />
      </template>

      <template #action="{ row }">
        <TableActions
          :actions="[{ text: t('common.edit'), onClick: () => onEdit(row) }]"
          :dropdown-actions="[
            {
              danger: true,
              text: t('common.remove'),
              onClick: () => onDelete(row),
            },
          ]"
        />
      </template>
    </Grid>
  </Page>
</template>
```

`Page`、`Button`、`StatusTag` 和 `TableActions` 是目标项目组件角色。迁移时使用现有设计系统组件，不为本案例创建第二套组件库，参见 `ENG-005`、`CMP-003`。
