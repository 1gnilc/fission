<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { MarketApi } from '#/api/market';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElMessage } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getProductCategoryList, removeProductCategory } from '#/api/market';
import { $t } from '#/locales';

import Form from './components/form.vue';
import { useColumns } from './data';

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<MarketApi.ProductCategory>({
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: { enabled: false },
    proxyConfig: {
      ajax: {
        async query() {
          return { list: await getProductCategoryList() };
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, refresh: true, zoom: true },
  } as VxeTableGridOptions<MarketApi.ProductCategory>,
});

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: MarketApi.ProductCategory) {
  formDrawerApi.setData(row).open();
}

async function onDelete(row: MarketApi.ProductCategory) {
  await removeProductCategory(row.id);
  ElMessage.success($t('page.marketCategory.messages.removeSuccess'));
  await gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="gridApi.query()" />
    <Grid :table-title="$t('page.marketCategory.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'market:category:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.marketCategory.actions.create') }}
        </VbenButton>
      </template>
      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'market:category:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'market:category:remove',
              danger: true,
              text: $t('page.rbacCommon.remove'),
              popConfirm: {
                title: $t('page.marketCategory.messages.removeConfirm', {
                  name: row.name,
                }),
                confirm: () => onDelete(row),
              },
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
