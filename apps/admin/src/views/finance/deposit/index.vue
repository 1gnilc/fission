<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type {
  DepositApi,
  PaymentChannelApi,
  PaymentProvider,
} from '#/api/finance';

import { onMounted, ref } from 'vue';

import { Page, useVbenDrawer } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import { ElAlert, ElButton, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getAdminDepositPage, getPaymentChannels } from '#/api/finance';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import {
  depositSourceMessageKeys,
  depositStatusMessageKeys,
} from '../message-keys';
import { formatPaymentChannelTitleAndProvider } from '../payment-channel-label';
import { paymentProviderOptions } from '../payment-provider-options';
import Completion from './components/completion.vue';
import Detail from './components/detail.vue';
import { useColumns, useGridFormSchema } from './data';

import '../alert.css';

const channels = ref<PaymentChannelApi.PaymentChannel[]>([]);
const channelLoadFailed = ref(false);
const loadFailed = ref(false);

const [CompletionDrawer, completionDrawerApi] = useVbenDrawer({
  connectedComponent: Completion,
  destroyOnClose: true,
});
const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<DepositApi.Deposit>({
  formOptions: {
    commonConfig: { labelWidth: 120 },
    schema: useGridFormSchema(channels),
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
            paymentChannelId: args.paymentChannelId,
            dialCode: args.dialCode,
            phone: args.phone,
            principalMax: args.principalMax,
            principalMin: args.principalMin,
            transactionNo: args.transactionNo,
          });
          const createdRange = toUtcRange(args.createdRange);
          const paidRange = toUtcRange(args.paidRange);
          try {
            const result = await getAdminDepositPage({
              paymentChannelId: filters.paymentChannelId,
              createdFrom: createdRange.from,
              createdTo: createdRange.to,
              currentPage: page.currentPage,
              dialCode: filters.dialCode,
              pageSize: page.pageSize,
              paidFrom: paidRange.from,
              paidTo: paidRange.to,
              phone: filters.phone,
              principalMax: filters.principalMax,
              principalMin: filters.principalMin,
              source: args.source,
              status: args.status,
              transactionNo: filters.transactionNo,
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
    toolbarConfig: {
      custom: true,
      refresh: true,
      search: true,
      zoom: true,
    },
  } as VxeTableGridOptions<DepositApi.Deposit>,
});

async function loadChannels() {
  channelLoadFailed.value = false;
  try {
    channels.value = await getPaymentChannels();
  } catch {
    channelLoadFailed.value = true;
  }
}

function onDetail(row: DepositApi.Deposit) {
  detailDrawerApi.setData(row).open();
}

function onComplete(row: DepositApi.Deposit) {
  if (row.status !== 'PENDING') return;
  completionDrawerApi.setData(row).open();
}

function statusType(status: DepositApi.DepositStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'CANCELLED') return 'info';
  return 'warning';
}

function providerLabel(provider: PaymentProvider) {
  return (
    paymentProviderOptions.find((option) => option.value === provider)?.label ??
    provider
  );
}

function paymentChannelLabel(row: DepositApi.Deposit) {
  return formatPaymentChannelTitleAndProvider(row, providerLabel(row.provider));
}

function onRetry() {
  void gridApi.query();
}

function onRetryChannels() {
  void loadChannels();
}

function onRefresh() {
  void gridApi.query();
}

onMounted(() => {
  void loadChannels();
});
</script>

<template>
  <Page auto-content-height>
    <CompletionDrawer @success="onRefresh" />
    <DetailDrawer />

    <ElAlert
      v-if="channelLoadFailed"
      :title="$t('page.finance.messages.loadFailed')"
      class="finance-record-alert"
      type="error"
      show-icon
    >
      <ElButton @click="onRetryChannels">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <ElAlert
      v-if="loadFailed"
      :title="$t('page.finance.messages.loadFailed')"
      class="finance-record-alert"
      type="error"
      show-icon
    >
      <ElButton @click="onRetry">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <Grid :table-title="$t('page.finance.deposit.title')">
      <template #customer="{ row }">
        +{{ row.dialCode }} {{ row.phone }}
      </template>

      <template #paymentChannel="{ row }">
        {{ paymentChannelLabel(row) }}
      </template>

      <template #status="{ row }">
        <ElTag :type="statusType(row.status)">
          {{ $t(depositStatusMessageKeys[row.status]) }}
        </ElTag>
      </template>

      <template #source="{ row }">
        {{ row.source ? $t(depositSourceMessageKeys[row.source]) : '' }}
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              text: $t('page.finance.common.detail'),
              onClick: () => onDetail(row),
            },
            {
              auth: 'finance:deposit:complete',
              ifShow: row.status === 'PENDING',
              text: $t('page.finance.deposit.complete'),
              onClick: () => onComplete(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
