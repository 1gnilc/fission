<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import { ElAlert, ElButton, ElMessage, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getDepositChannels, removeDepositChannel } from '#/api';
import { $t } from '#/locales';

import { useColumns } from './data';
import Form from './modules/form.vue';

const loadFailed = ref(false);

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.DepositChannel>({
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: { enabled: false },
    proxyConfig: {
      ajax: {
        async query() {
          loadFailed.value = false;
          try {
            const list = await getDepositChannels();
            return { list, total: list.length };
          } catch (error) {
            loadFailed.value = true;
            throw error;
          }
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, refresh: true, zoom: true },
  } as VxeTableGridOptions<FinanceApi.DepositChannel>,
});

function onCreate() {
  formDrawerApi.setData({ status: true }).open();
}

function onEdit(row: FinanceApi.DepositChannel) {
  formDrawerApi.setData(row).open();
}

async function onDelete(row: FinanceApi.DepositChannel) {
  await removeDepositChannel(row.id);
  ElMessage.success($t('page.finance.messages.removed'));
  await gridApi.query();
}

function onRefresh() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="onRefresh" />

    <ElAlert
      v-if="loadFailed"
      :title="$t('page.finance.messages.loadFailed')"
      type="error"
      show-icon
    >
      <ElButton @click="onRefresh">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <Grid :table-title="$t('page.finance.depositChannel.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'finance:deposit-channel:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.finance.common.create') }}
        </VbenButton>
      </template>

      <template #status="{ row }">
        <ElTag :type="row.status ? 'success' : 'info'" effect="plain">
          {{
            $t(
              row.status
                ? 'page.rbacCommon.enabled'
                : 'page.rbacCommon.disabled',
            )
          }}
        </ElTag>
      </template>

      <template #updated="{ row }">
        {{ formatDateTime(row.updateTime ?? row.createTime) }}
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'finance:deposit-channel:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:deposit-channel:remove',
              danger: true,
              text: $t('page.rbacCommon.remove'),
              popConfirm: {
                title: $t('page.finance.messages.removeConfirm'),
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
