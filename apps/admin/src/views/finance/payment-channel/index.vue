<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { PaymentChannelApi } from '#/api/finance';

import { ref } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElAlert, ElButton, ElMessageBox, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  getPaymentChannels,
  queryPaymentChannelMchBalance,
} from '#/api/finance';
import { $t } from '#/locales';

import { defaultPaymentProvider } from '../payment-provider-options';
import Form from './components/form.vue';
import { useColumns } from './data';

const loadFailed = ref(false);
const queryingBalanceIds = ref(new Set<string>());

const [FormDrawer, formDrawerApi] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<PaymentChannelApi.PaymentChannel>({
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
            const list = await getPaymentChannels();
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
  } as VxeTableGridOptions<PaymentChannelApi.PaymentChannel>,
});

function onCreate() {
  formDrawerApi
    .setData({ enabled: true, provider: defaultPaymentProvider })
    .open();
}

function onEdit(row: PaymentChannelApi.PaymentChannel) {
  formDrawerApi.setData(row).open();
}

function onRefresh() {
  void gridApi.query();
}

async function onQueryMchBalance(row: PaymentChannelApi.PaymentChannel) {
  if (queryingBalanceIds.value.has(row.id)) return;
  queryingBalanceIds.value = new Set(queryingBalanceIds.value).add(row.id);
  try {
    const result = await queryPaymentChannelMchBalance(row.id);
    await gridApi.query();
    const unknownBalance = $t('page.finance.paymentChannel.balanceUnknown');
    await ElMessageBox.alert(
      $t('page.finance.paymentChannel.balanceResult', {
        available: result.availableAmount,
        frozen: result.frozenAmount ?? unknownBalance,
        total: result.totalAmount ?? unknownBalance,
      }),
      $t('page.finance.paymentChannel.queryBalance'),
    );
  } finally {
    const remaining = new Set(queryingBalanceIds.value);
    remaining.delete(row.id);
    queryingBalanceIds.value = remaining;
  }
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

    <Grid :table-title="$t('page.finance.paymentChannel.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'finance:payment-channel:create'"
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

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'finance:payment-channel:update',
              text: $t('page.rbacCommon.edit'),
              onClick: () => onEdit(row),
            },
            {
              loading: queryingBalanceIds.has(row.id),
              text: $t('page.finance.paymentChannel.queryBalance'),
              onClick: () => onQueryMchBalance(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
