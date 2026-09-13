<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { MarketApi } from '#/api/market';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElImage, ElMessage, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getProductPage, removeProduct } from '#/api/market';
import { $t } from '#/locales';

import Form from './components/form.vue';
import { useColumns, useGridFormSchema } from './data';

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<MarketApi.Product>({
  formOptions: { schema: useGridFormSchema(), submitOnChange: false },
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          const result = await getProductPage({
            categoryId: args.categoryId,
            currentPage: page.currentPage,
            name: args.name,
            pageSize: page.pageSize,
            status: args.status,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { height: 72, keyField: 'id' },
    toolbarConfig: {
      custom: true,
      refresh: true,
      search: true,
      zoom: true,
    },
  } as VxeTableGridOptions<MarketApi.Product>,
});

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: MarketApi.Product) {
  formDrawerApi.setData(row).open();
}

async function onDelete(row: MarketApi.Product) {
  await removeProduct(row.id);
  ElMessage.success($t('page.marketProduct.messages.removeSuccess'));
  await gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="gridApi.query()" />
    <Grid :table-title="$t('page.marketProduct.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'market:product:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.marketProduct.actions.create') }}
        </VbenButton>
      </template>
      <template #image="{ row }">
        <ElImage
          :alt="row.name"
          :preview-src-list="[row.imageUrl]"
          :src="row.imageUrl"
          class="market-product__image"
          fit="cover"
          preview-teleported
        />
      </template>
      <template #status="{ row }">
        <ElTag
          :type="row.status === 'ENABLED' ? 'success' : 'info'"
          effect="plain"
        >
          {{
            row.status === 'ENABLED'
              ? $t('page.marketCommon.enabled')
              : $t('page.marketCommon.disabled')
          }}
        </ElTag>
      </template>
      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'market:product:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'market:product:remove',
              danger: true,
              text: $t('page.rbacCommon.remove'),
              popConfirm: {
                title: $t('page.marketProduct.messages.removeConfirm', {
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

<style scoped>
.market-product__image {
  width: 52px;
  height: 52px;
  border-radius: 4px;
}
</style>
