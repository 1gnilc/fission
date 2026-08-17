<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { nextTick, onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElMessage,
  ElMessageBox,
  ElTag,
} from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  completeAdminDeposit,
  getAdminDepositDetail,
  getAdminDepositPage,
  getPaymentChannels,
  getProviderCallbackLogPage,
  getProviderCallbackPayload,
} from '#/api';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import { useCallbackColumns, useColumns, useGridFormSchema } from './data';

const channels = ref<FinanceApi.PaymentChannel[]>([]);
const channelLoadFailed = ref(false);
const loadFailed = ref(false);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailFailed = ref(false);
const detail = ref<FinanceApi.DepositDetail>();
const selectedDeposit = ref<FinanceApi.Deposit>();
const logsOpen = ref(false);
const callbackLoadFailed = ref(false);
const payloadOpen = ref(false);
const payloadLoading = ref(false);
const payload = ref('');
const completingTransactionNos = ref(new Set<string>());

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.Deposit>({
  formOptions: {
    schema: useGridFormSchema(channels),
    submitOnChange: false,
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
  } as VxeTableGridOptions<FinanceApi.Deposit>,
});

const [CallbackGrid, callbackGridApi] =
  useVbenVxeGrid<FinanceApi.ProviderCallbackLog>({
    gridOptions: {
      columns: useCallbackColumns(),
      height: 'auto',
      pagerConfig: {},
      proxyConfig: {
        autoLoad: false,
        ajax: {
          async query({ page }) {
            const row = selectedDeposit.value;
            if (!row) return { list: [], total: 0 };
            callbackLoadFailed.value = false;
            try {
              const result = await getProviderCallbackLogPage({
                currentPage: page.currentPage,
                pageSize: page.pageSize,
                transactionNo: row.transactionNo,
              });
              return { list: result.list, total: result.totalCount };
            } catch (error) {
              callbackLoadFailed.value = true;
              throw error;
            }
          },
        },
        showLoading: false,
      },
      rowConfig: { keyField: 'id' },
      toolbarConfig: { custom: true, refresh: true, zoom: true },
    } as VxeTableGridOptions<FinanceApi.ProviderCallbackLog>,
  });

async function loadChannels() {
  channelLoadFailed.value = false;
  try {
    channels.value = await getPaymentChannels();
  } catch {
    channelLoadFailed.value = true;
  }
}

async function onDetail(row: FinanceApi.Deposit) {
  selectedDeposit.value = row;
  detail.value = undefined;
  detailFailed.value = false;
  detailOpen.value = true;
  detailLoading.value = true;
  try {
    detail.value = await getAdminDepositDetail(row.transactionNo);
  } catch {
    detailFailed.value = true;
  } finally {
    detailLoading.value = false;
  }
}

async function onComplete(row: FinanceApi.Deposit) {
  if (row.status !== 'PENDING') return;
  let result: Awaited<ReturnType<typeof ElMessageBox.prompt>>;
  try {
    result = await ElMessageBox.prompt(
      $t('page.finance.deposit.completeReason'),
      $t('page.finance.deposit.complete'),
      {
        inputPattern: /\S/u,
        inputType: 'textarea',
        type: 'warning',
      },
    );
  } catch {
    return;
  }
  if (completingTransactionNos.value.has(row.transactionNo)) return;
  completingTransactionNos.value = new Set(completingTransactionNos.value).add(
    row.transactionNo,
  );
  try {
    await completeAdminDeposit(row.transactionNo, result.value.trim());
    ElMessage.success($t('page.finance.messages.saved'));
    await gridApi.query();
  } finally {
    const remaining = new Set(completingTransactionNos.value);
    remaining.delete(row.transactionNo);
    completingTransactionNos.value = remaining;
  }
}

async function onLogs(row: FinanceApi.Deposit) {
  selectedDeposit.value = row;
  logsOpen.value = true;
  await nextTick();
  await callbackGridApi.query();
}

async function onPayload(row: FinanceApi.ProviderCallbackLog) {
  payloadOpen.value = true;
  payloadLoading.value = true;
  payload.value = '';
  try {
    const result = await getProviderCallbackPayload(row.id);
    payload.value = result.payload;
  } finally {
    payloadLoading.value = false;
  }
}

function statusType(status: FinanceApi.DepositStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'CANCELLED') return 'info';
  return 'warning';
}

function onRetry() {
  void gridApi.query();
}

function onRetryChannels() {
  void loadChannels();
}

function onRetryCallbackLogs() {
  void callbackGridApi.query();
}

onMounted(() => {
  void loadChannels();
});
</script>

<template>
  <Page auto-content-height>
    <ElAlert
      v-if="channelLoadFailed"
      :title="$t('page.finance.messages.loadFailed')"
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

      <template #status="{ row }">
        <ElTag :type="statusType(row.status)">
          {{ $t(`page.finance.depositStatuses.${row.status}`) }}
        </ElTag>
      </template>

      <template #source="{ row }">
        {{ row.source ? $t(`page.finance.depositSources.${row.source}`) : '' }}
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
              loading: completingTransactionNos.has(row.transactionNo),
              text: $t('page.finance.deposit.complete'),
              onClick: () => onComplete(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:provider-callback:log',
              text: $t('page.finance.deposit.callbackLogs'),
              onClick: () => onLogs(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>

    <ElDialog
      v-model="detailOpen"
      :title="$t('page.finance.deposit.detailTitle')"
      width="min(92vw, 760px)"
    >
      <ElAlert
        v-if="detailFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
      >
        <ElButton v-if="selectedDeposit" @click="onDetail(selectedDeposit)">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <ElDescriptions v-else v-loading="detailLoading" :column="1" border>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.transactionStatus')"
        >
          {{ detail?.transactionStatus }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.provider')">
          {{ detail?.provider }}
        </ElDescriptionsItem>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.providerChannelCode')"
        >
          {{ detail?.providerChannelCode }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.mchId')">
          {{ detail?.mchId }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.endpoint')">
          {{ detail?.endpoint }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.checkoutUrl')">
          {{ detail?.checkoutUrl || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.collectionRedirectUrl')"
        >
          {{ detail?.collectionRedirectUrl }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.callbackUrl')">
          {{ detail?.callbackUrl }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.reason')">
          {{ detail?.completionReason || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>

    <ElDialog
      v-model="logsOpen"
      :title="$t('page.finance.deposit.callbackLogs')"
      width="min(96vw, 1000px)"
    >
      <ElAlert
        v-if="callbackLoadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
      >
        <ElButton @click="onRetryCallbackLogs">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <CallbackGrid>
        <template #action="{ row }">
          <VbenTableAction
            :actions="[
              {
                auth: 'finance:provider-callback:payload',
                text: $t('page.finance.deposit.payload'),
                onClick: () => onPayload(row),
              },
            ]"
            align="center"
          />
        </template>
      </CallbackGrid>
    </ElDialog>

    <ElDialog
      v-model="payloadOpen"
      :title="$t('page.finance.deposit.payload')"
      width="min(92vw, 760px)"
    >
      <pre v-loading="payloadLoading" class="finance-records__payload">{{
        payload
      }}</pre>
    </ElDialog>
  </Page>
</template>

<style scoped>
.finance-records__payload {
  min-height: 8rem;
  max-height: 60vh;
  padding: 1rem;
  overflow: auto;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  background: var(--el-fill-color-lighter);
}
</style>
