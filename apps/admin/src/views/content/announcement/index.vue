<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api/content';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import { ElMessage, ElMessageBox, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  disableAnnouncement,
  enableAnnouncement,
  getAnnouncementPage,
  removeAnnouncement,
} from '#/api/content';
import { $t } from '#/locales';

import { announcementScopeMessageKeys } from '../message-keys';
import Form from './components/form.vue';
import { useColumns } from './data';

const { hasAccessByCodes } = useAccess();
const canEnable = hasAccessByCodes(['content:announcement:enable']);
const canDisable = hasAccessByCodes(['content:announcement:disable']);
const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<ContentApi.Announcement>({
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
          const result = await getAnnouncementPage({
            currentPage: page.currentPage,
            pageSize: page.pageSize,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, refresh: true, zoom: true },
  } as VxeTableGridOptions<ContentApi.Announcement>,
});

function getEnglishTitle(row: ContentApi.Announcement) {
  return (
    row.variants.find((variant) => variant.locale === 'en-US')?.title ?? ''
  );
}

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: ContentApi.Announcement) {
  formDrawerApi.setData({ row }).open();
}

async function onEnabledChange(enabled: boolean, row: ContentApi.Announcement) {
  try {
    await ElMessageBox.confirm(
      $t('page.announcement.messages.statusConfirm'),
      $t('page.announcement.messages.statusTitle'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  try {
    await (enabled ? enableAnnouncement(row.id) : disableAnnouncement(row.id));
    ElMessage.success($t('page.announcement.messages.statusSuccess'));
    await gridApi.query();
    return true;
  } catch {
    return false;
  }
}

async function onDelete(row: ContentApi.Announcement) {
  await removeAnnouncement(row.id);
  ElMessage.success($t('page.announcement.messages.removeSuccess'));
  await gridApi.query();
}

function refresh() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="refresh" />
    <Grid :table-title="$t('page.announcement.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'content:announcement:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.announcement.actions.create') }}
        </VbenButton>
      </template>

      <template #title="{ row }">
        <span class="announcement-management__title">
          {{ getEnglishTitle(row) }}
        </span>
      </template>
      <template #scope="{ row }">
        <ElTag effect="plain">
          {{ $t(announcementScopeMessageKeys[row.scope]) }}
        </ElTag>
      </template>
      <template #recipientCount="{ row }">
        {{ row.scope === 'SPECIFIC_CUSTOMERS' ? row.recipientCount : '—' }}
      </template>
      <template #publishedAt="{ row }">
        {{ row.publishedAt ? formatDateTime(row.publishedAt) : '—' }}
      </template>
      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'content:announcement:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'content:announcement:remove',
              danger: true,
              text: $t('page.rbacCommon.remove'),
              popConfirm: {
                title: $t('page.announcement.messages.removeConfirm'),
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
.announcement-management__title {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow-wrap: anywhere;
}
</style>
