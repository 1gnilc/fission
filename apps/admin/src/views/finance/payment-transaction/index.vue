<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { PaymentProvider, PaymentTransactionApi } from '#/api/finance';

import { ref } from 'vue';

import { Page, useVbenDrawer } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import { ElAlert, ElButton, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getPaymentTransactionPage } from '#/api/finance';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import {
  paymentTransactionStatusMessageKeys,
  paymentTransactionTypeMessageKeys,
} from '../message-keys';
import { formatPaymentChannel } from '../payment-channel-label';
import { paymentProviderOptions } from '../payment-provider-options';
import Detail from './components/detail.vue';
import { paymentOperationLabel, useColumns, useGridFormSchema } from './data';

const loadFailed = ref(false);

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});

const [Grid, gridApi] =
  useVbenVxeGrid<PaymentTransactionApi.PaymentTransaction>({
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
              providerTransactionNo: args.providerTransactionNo,
              transactionNo: args.transactionNo,
            });
            const initiatedRange = toUtcRange(args.initiatedRange);
            try {
              const result = await getPaymentTransactionPage({
                currentPage: page.currentPage,
                initiatedFrom: initiatedRange.from,
                initiatedTo: initiatedRange.to,
                pageSize: page.pageSize,
                provider: args.provider,
                providerTransactionNo: filters.providerTransactionNo,
                status: args.status,
                transactionNo: filters.transactionNo,
                type: args.type,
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
      toolbarConfig: { custom: true, refresh: true, search: true, zoom: true },
    } as VxeTableGridOptions<PaymentTransactionApi.PaymentTransaction>,
  });

function onDetail(row: PaymentTransactionApi.PaymentTransaction) {
  detailDrawerApi.setData(row).open();
}

function providerLabel(provider: PaymentProvider) {
  return (
    paymentProviderOptions.find((option) => option.value === provider)?.label ??
    provider
  );
}

function paymentChannelLabel(row: PaymentTransactionApi.PaymentTransaction) {
  return formatPaymentChannel(row, providerLabel(row.provider));
}

function statusType(status: PaymentTransactionApi.PaymentTransactionStatus) {
  if (status === 'COMPLETED') return 'success';
  if (status === 'FAILED' || status === 'CLOSED') return 'danger';
  return 'warning';
}

function onRetry() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <DetailDrawer />

    <ElAlert
      v-if="loadFailed"
      :title="$t('page.finance.messages.loadFailed')"
      class="payment-transaction-page__alert"
      type="error"
      show-icon
    >
      <ElButton @click="onRetry">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <Grid :table-title="$t('page.finance.paymentTransaction.title')">
      <template #type="{ row }">
        {{ $t(paymentTransactionTypeMessageKeys[row.type]) }}
      </template>

      <template #paymentOperation="{ row }">
        {{ paymentOperationLabel(row.operation) }}
      </template>

      <template #status="{ row }">
        <ElTag :type="statusType(row.status)">
          {{ $t(paymentTransactionStatusMessageKeys[row.status]) }}
        </ElTag>
      </template>

      <template #paymentChannel="{ row }">
        {{ paymentChannelLabel(row) }}
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              text: $t('page.finance.common.detail'),
              onClick: () => onDetail(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
