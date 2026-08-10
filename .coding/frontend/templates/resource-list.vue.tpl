<script setup lang="ts">
import type { __RESOURCE_API_NAMESPACE__ } from '@/api';
import type { __RESOURCE_NAME__DrawerData } from './modules/form.vue';

import { notify, t, useDrawer, useGrid } from '@/ui';
import {
  get__RESOURCE_NAME__Page,
  remove__RESOURCE_NAME__,
} from '@/api';

import { useColumns, useGridFormSchema } from './data';
import Form from './modules/form.vue';

const [FormDrawer, formDrawerApi] = useDrawer<__RESOURCE_NAME__DrawerData>({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useGrid<
  __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__
>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
  },
  columns: useColumns(),
  keyField: 'id',
  async query({ page }, filters) {
    const result = await get__RESOURCE_NAME__Page({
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

function onEdit(row: __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__) {
  formDrawerApi.setData({ row }).open();
}

async function onDelete(
  row: __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__,
) {
  await remove__RESOURCE_NAME__(row.id);
  notify.success(t('__MESSAGE_PREFIX__.messages.removeSuccess'));
  await gridApi.query();
}

function refresh() {
  void gridApi.query();
}
</script>

<template>
  <Page>
    <FormDrawer @success="refresh" />
    <Grid :table-title="t('__MESSAGE_PREFIX__.title')">
      <template #toolbar-tools>
        <Button v-access="'__ACCESS_PREFIX__:create'" @click="onCreate">
          {{ t('__MESSAGE_PREFIX__.actions.create') }}
        </Button>
      </template>

      <template #status="{ row }">
        <StatusTag :status="row.status" />
      </template>

      <template #action="{ row }">
        <TableActions
          :actions="[
            {
              auth: '__ACCESS_PREFIX__:update',
              text: t('common.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: '__ACCESS_PREFIX__:remove',
              danger: true,
              text: t('common.remove'),
              popConfirm: {
                title: t('__MESSAGE_PREFIX__.messages.removeConfirm', {
                  name: row.name,
                }),
                confirm: () => onDelete(row),
              },
            },
          ]"
        />
      </template>
    </Grid>
  </Page>
</template>
