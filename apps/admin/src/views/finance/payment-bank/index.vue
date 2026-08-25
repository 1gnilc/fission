<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElAlert, ElButton, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getPaymentBankPage } from '#/api';
import { $t } from '#/locales';

import { paymentProviderOptions } from '../payment-provider-options';
import { useColumns } from './data';
import Form from './modules/form.vue';
import Import from './modules/import.vue';

const loadFailed = ref(false);

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});
const [ImportDrawer, importDrawerApi] = useVbenDrawer({
  connectedComponent: Import,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.PaymentBank>({
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }) {
          loadFailed.value = false;
          try {
            const result = await getPaymentBankPage({
              currentPage: page.currentPage,
              pageSize: page.pageSize,
            });
            return { list: result.list, total: result.totalCount };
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
  } as VxeTableGridOptions<FinanceApi.PaymentBank>,
});

function onCreate() {
  formDrawerApi.setData({ enabled: true, providerBankCodes: [] }).open();
}

function onImport() {
  importDrawerApi.open();
}

function onEdit(row: FinanceApi.PaymentBank) {
  formDrawerApi.setData(row).open();
}

function onRefresh() {
  void gridApi.query();
}

function providerLabel(provider: FinanceApi.PaymentProvider) {
  return (
    paymentProviderOptions.find((option) => option.value === provider)?.label ??
    provider
  );
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="onRefresh" />
    <ImportDrawer @success="onRefresh" />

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

    <Grid :table-title="$t('page.finance.paymentBank.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'finance:payment-bank:import'"
          size="sm"
          variant="outline"
          @click="onImport"
        >
          <IconifyIcon icon="lucide:file-up" class="mr-2 size-4" />
          {{ $t('page.finance.paymentBank.import') }}
        </VbenButton>
        <VbenButton
          v-access:code="'finance:payment-bank:create'"
          size="sm"
          @click="onCreate"
        >
          <IconifyIcon icon="lucide:plus" class="mr-2 size-4" />
          {{ $t('page.finance.common.create') }}
        </VbenButton>
      </template>

      <template #enabled="{ row }">
        <ElTag :type="row.enabled ? 'success' : 'info'" effect="plain">
          {{
            $t(
              row.enabled
                ? 'page.rbacCommon.enabled'
                : 'page.rbacCommon.disabled',
            )
          }}
        </ElTag>
      </template>

      <template #providerBankCodes="{ row }">
        <div class="flex flex-wrap gap-1">
          <ElTag
            v-for="providerBankCode in row.providerBankCodes"
            :key="providerBankCode.provider"
            effect="plain"
          >
            {{ providerLabel(providerBankCode.provider) }}:
            {{ providerBankCode.bankCode }}
          </ElTag>
          <span v-if="row.providerBankCodes.length === 0">-</span>
        </div>
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'finance:payment-bank:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
