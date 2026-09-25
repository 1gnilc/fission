<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { trimToNull } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElMessage,
  ElMessageBox,
  ElPopover,
  ElTag,
} from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getPaymentBankPage, synchronizePaymentBanks } from '#/api';
import { $t } from '#/locales';

import { paymentProviderOptions } from '../payment-provider-options';
import { useColumns, useGridFormSchema } from './data';
import Form from './modules/form.vue';
import Import from './modules/import.vue';

const loadFailed = ref(false);
const synchronizing = ref(false);

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});
const [ImportDrawer, importDrawerApi] = useVbenDrawer({
  connectedComponent: Import,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.PaymentBank>({
  formOptions: {
    commonConfig: { labelWidth: 120 },
    schema: useGridFormSchema(),
    submitOnChange: false,
    collapsed: true,
  },
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          loadFailed.value = false;
          const filters = trimToNull({
            bankCode: args.bankCode,
            name: args.name,
            symbol: args.symbol,
          });
          try {
            const result = await getPaymentBankPage({
              bankCode: filters.bankCode,
              currentPage: page.currentPage,
              enabled:
                typeof args.enabled === 'boolean' ? args.enabled : undefined,
              name: filters.name,
              pageSize: page.pageSize,
              provider: args.provider,
              symbol: filters.symbol,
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

async function onSynchronize() {
  if (synchronizing.value) return;
  synchronizing.value = true;
  try {
    try {
      await ElMessageBox.confirm(
        $t('page.finance.paymentBank.synchronizeConfirm'),
        $t('page.finance.paymentBank.synchronize'),
        { type: 'warning' },
      );
    } catch (error) {
      if (error === 'cancel' || error === 'close') return;
      throw error;
    }
    const result = await synchronizePaymentBanks();
    if (result.succeededCount === 0 && result.failedCount === 0) {
      ElMessage.info($t('page.finance.paymentBank.synchronizeEmpty'));
    } else {
      const message = $t('page.finance.paymentBank.synchronizeResult', result);
      if (result.failedCount > 0) ElMessage.warning(message);
      else ElMessage.success(message);
    }
    if (result.succeededCount > 0) await gridApi.query();
  } finally {
    synchronizing.value = false;
  }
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
          v-access:code="'finance:payment-bank:synchronize'"
          size="sm"
          variant="outline"
          :disabled="synchronizing"
          :loading="synchronizing"
          @click="onSynchronize"
        >
          <IconifyIcon icon="lucide:refresh-cw" class="mr-2 size-4" />
          {{ $t('page.finance.paymentBank.synchronize') }}
        </VbenButton>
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
        <div class="flex min-w-0 items-center gap-1 overflow-hidden">
          <ElTag
            v-for="providerBankCode in row.providerBankCodes.slice(0, 2)"
            :key="providerBankCode.provider"
            class="max-w-48 shrink truncate"
            effect="plain"
            size="small"
          >
            {{ providerLabel(providerBankCode.provider) }}:
            {{ providerBankCode.bankCode }}
          </ElTag>
          <ElPopover
            v-if="row.providerBankCodes.length > 2"
            effect="light"
            placement="bottom-start"
            trigger="click"
            :width="360"
          >
            <template #reference>
              <button
                type="button"
                :aria-label="
                  $t('page.finance.paymentBank.providerCodeCount', {
                    count: row.providerBankCodes.length,
                  })
                "
                class="bg-muted text-muted-foreground hover:text-foreground focus-visible:ring-ring inline-flex h-6 shrink-0 cursor-pointer items-center rounded-md px-2 text-xs transition-colors focus-visible:outline-none focus-visible:ring-2"
              >
                +{{ row.providerBankCodes.length - 2 }}
              </button>
            </template>
            <div class="text-muted-foreground mb-2 text-xs">
              {{
                $t('page.finance.paymentBank.providerCodeCount', {
                  count: row.providerBankCodes.length,
                })
              }}
            </div>
            <div class="flex max-w-full flex-wrap gap-1.5">
              <ElTag
                v-for="providerBankCode in row.providerBankCodes"
                :key="providerBankCode.provider"
                effect="plain"
                size="small"
              >
                {{ providerLabel(providerBankCode.provider) }}:
                {{ providerBankCode.bankCode }}
              </ElTag>
            </div>
          </ElPopover>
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
