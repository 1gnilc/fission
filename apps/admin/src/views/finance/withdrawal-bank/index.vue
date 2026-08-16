<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElAlert, ElButton, ElMessage, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getWithdrawalBanks, removeWithdrawalBank } from '#/api';
import { $t } from '#/locales';

import { useColumns } from './data';
import Form from './modules/form.vue';

const loadFailed = ref(false);

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.WithdrawalBank>({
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
            const list = await getWithdrawalBanks();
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
  } as VxeTableGridOptions<FinanceApi.WithdrawalBank>,
});

function onCreate() {
  formDrawerApi.setData({ status: true }).open();
}

function onEdit(row: FinanceApi.WithdrawalBank) {
  formDrawerApi.setData(row).open();
}

async function onDelete(row: FinanceApi.WithdrawalBank) {
  await removeWithdrawalBank(row.id);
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

    <Grid :table-title="$t('page.finance.withdrawalBank.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'finance:withdrawal-bank:create'"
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

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'finance:withdrawal-bank:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:withdrawal-bank:remove',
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
