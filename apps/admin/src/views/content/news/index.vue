<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { ContentApi } from '#/api/content';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { trimToNull } from '@vben/utils';

import { ElImage, ElMessage, ElMessageBox } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  disableNews,
  enableNews,
  getNewsPage,
  removeNews,
  setNewsViewCount,
} from '#/api/content';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import Form from './components/form.vue';
import { useColumns, useGridFormSchema } from './data';

const VIEW_COUNT_PATTERN = /^(?:0|[1-9]\d*)$/;

const { hasAccessByCodes } = useAccess();
const canEnable = hasAccessByCodes(['content:news:enable']);
const canDisable = hasAccessByCodes(['content:news:disable']);
const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<ContentApi.News>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
  },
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
        async query({ page }, args) {
          const filters = trimToNull({ title: args.title });
          const publicationTimeRange = toUtcRange(args.publicationTimeRange);
          const result = await getNewsPage({
            currentPage: page.currentPage,
            enabled:
              typeof args.enabled === 'boolean' ? args.enabled : undefined,
            pageSize: page.pageSize,
            publicationTimeFrom: publicationTimeRange.from,
            publicationTimeTo: publicationTimeRange.to,
            title: filters.title,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { height: 72, keyField: 'id' },
    toolbarConfig: { custom: true, refresh: true, search: true, zoom: true },
  } as VxeTableGridOptions<ContentApi.News>,
});

function getEnglishTitle(row: ContentApi.News) {
  return (
    row.variants.find((variant) => variant.locale === 'en-US')?.title ?? ''
  );
}

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: ContentApi.News) {
  formDrawerApi.setData({ row }).open();
}

async function onEnabledChange(enabled: boolean, row: ContentApi.News) {
  try {
    await ElMessageBox.confirm(
      $t('page.news.messages.statusConfirm'),
      $t('page.news.messages.statusTitle'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  try {
    await (enabled ? enableNews(row.id) : disableNews(row.id));
    ElMessage.success($t('page.news.messages.statusSuccess'));
    return true;
  } catch {
    return false;
  }
}

async function onViewCount(row: ContentApi.News) {
  let viewCount: string;
  try {
    const { value } = await ElMessageBox.prompt(
      $t('page.news.messages.viewCountPrompt'),
      $t('page.news.messages.viewCountTitle'),
      {
        inputPattern: VIEW_COUNT_PATTERN,
        inputType: 'number',
        inputValue: row.viewCount,
        inputErrorMessage: $t('page.news.validation.viewCount'),
      },
    );
    viewCount = value;
  } catch {
    return;
  }
  try {
    await setNewsViewCount(row.id, viewCount);
    ElMessage.success($t('page.news.messages.viewCountSuccess'));
    await gridApi.query();
  } catch {
    // The request boundary presents the error; the current list value remains unchanged.
  }
}

async function onDelete(row: ContentApi.News) {
  await removeNews(row.id);
  ElMessage.success($t('page.news.messages.removeSuccess'));
  await gridApi.query();
}

function refresh() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="refresh" />
    <Grid :table-title="$t('page.news.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'content:news:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.news.actions.create') }}
        </VbenButton>
      </template>

      <template #cover="{ row }">
        <ElImage
          class="news-management__cover"
          fit="cover"
          :src="row.coverImageUrl"
          :preview-src-list="[row.coverImageUrl]"
          :alt="$t('page.news.table.cover')"
          preview-teleported
        />
      </template>
      <template #title="{ row }">
        <span class="news-management__title">{{ getEnglishTitle(row) }}</span>
      </template>
      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'content:news:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
            {
              auth: 'content:news:view-count',
              text: $t('page.news.actions.viewCount'),
              onClick: () => onViewCount(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'content:news:remove',
              danger: true,
              text: $t('page.rbacCommon.remove'),
              popConfirm: {
                title: $t('page.news.messages.removeConfirm'),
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
.news-management__cover {
  width: 64px;
  aspect-ratio: 4 / 3;
  border-radius: 4px;
}

.news-management__title {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow-wrap: anywhere;
}
</style>
