<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api/content';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElImage, ElMessage, ElMessageBox } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  disableBanner,
  enableBanner,
  getBannerPage,
  removeBanner,
} from '#/api/content';
import { $t } from '#/locales';

import Form from './components/form.vue';
import { useColumns } from './data';

const { hasAccessByCodes } = useAccess();
const canEnable = hasAccessByCodes(['content:banner:enable']);
const canDisable = hasAccessByCodes(['content:banner:disable']);
const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<ContentApi.Banner>({
  gridOptions: {
    columns: useColumns(
      canEnable || canDisable ? onEnabledChange : undefined,
      (enabled) => (enabled ? canEnable : canDisable),
    ),
    height: 'auto',
    keepSource: true,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }) {
          const result = await getBannerPage({
            currentPage: page.currentPage,
            pageSize: page.pageSize,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { height: 82, keyField: 'id' },
    toolbarConfig: { custom: true, refresh: true, zoom: true },
  } as VxeTableGridOptions<ContentApi.Banner>,
});

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: ContentApi.Banner) {
  formDrawerApi.setData({ row }).open();
}

async function onEnabledChange(enabled: boolean, row: ContentApi.Banner) {
  try {
    await ElMessageBox.confirm(
      $t('page.banner.messages.statusConfirm'),
      $t('page.banner.messages.statusTitle'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  try {
    await (enabled ? enableBanner(row.id) : disableBanner(row.id));
    ElMessage.success($t('page.banner.messages.statusSuccess'));
    return true;
  } catch {
    return false;
  }
}

async function onDelete(row: ContentApi.Banner) {
  await removeBanner(row.id);
  ElMessage.success($t('page.banner.messages.removeSuccess'));
  await gridApi.query();
}

function refresh() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="refresh" />
    <Grid :table-title="$t('page.banner.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'content:banner:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.banner.actions.create') }}
        </VbenButton>
      </template>

      <template #image="{ row }">
        <ElImage
          class="banner-management__image"
          fit="cover"
          preview-teleported
          :src="row.imageUrl"
          :preview-src-list="[row.imageUrl]"
          :alt="$t('page.banner.table.image')"
        />
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'content:banner:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'content:banner:remove',
              danger: true,
              text: $t('page.rbacCommon.remove'),
              popConfirm: {
                title: $t('page.banner.messages.removeConfirm'),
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
.banner-management__image {
  width: 128px;
  aspect-ratio: 710 / 276;
  border-radius: 4px;
}
</style>
