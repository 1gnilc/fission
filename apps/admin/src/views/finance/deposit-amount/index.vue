<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { DepositAmountOptionApi } from '#/api/finance';

import { ref } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import { ElAlert, ElButton, ElMessage } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  getDepositAmountOptions,
  removeDepositAmountOption,
} from '#/api/finance';
import { $t } from '#/locales';

import Form from './components/form.vue';
import { useColumns } from './data';

const loadFailed = ref(false);

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] =
  useVbenVxeGrid<DepositAmountOptionApi.DepositAmountOption>({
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
              const list = await getDepositAmountOptions();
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
    } as VxeTableGridOptions<DepositAmountOptionApi.DepositAmountOption>,
  });

function onCreate() {
  formDrawerApi.setData({}).open();
}

function onEdit(row: DepositAmountOptionApi.DepositAmountOption) {
  formDrawerApi.setData(row).open();
}

async function onDelete(row: DepositAmountOptionApi.DepositAmountOption) {
  await removeDepositAmountOption(row.id);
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

    <Grid :table-title="$t('page.finance.depositAmount.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'finance:deposit-amount:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.finance.common.create') }}
        </VbenButton>
      </template>

      <template #updated="{ row }">
        {{ formatDateTime(row.updateTime ?? row.createTime) }}
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'finance:deposit-amount:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:deposit-amount:remove',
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
