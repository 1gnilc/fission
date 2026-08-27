<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
} from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  getAdminDepositDetail,
  getPaymentTransactionData,
  getProviderCallbackLogPage,
  getProviderCallbackPayload,
} from '#/api';
import { $t } from '#/locales';

import { useCallbackColumns } from '../data';

const deposit = ref<FinanceApi.Deposit>();
const detail = ref<FinanceApi.DepositDetail>();
const detailLoading = ref(false);
const detailFailed = ref(false);
const transactionData = ref<FinanceApi.PaymentTransactionData>();
const transactionDataLoading = ref(false);
const callbackLogsVisible = ref(false);
const callbackLoadFailed = ref(false);
const payload = ref('');
const payloadVisible = ref(false);
const payloadLoading = ref(false);
let payloadSequence = 0;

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
            const current = deposit.value;
            if (!current) return { list: [], total: 0 };
            callbackLoadFailed.value = false;
            try {
              const result = await getProviderCallbackLogPage({
                currentPage: page.currentPage,
                pageSize: page.pageSize,
                transactionNo: current.transactionNo,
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

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(open) {
    if (!open) {
      deposit.value = undefined;
      detail.value = undefined;
      return;
    }
    deposit.value = drawerApi.getData<FinanceApi.Deposit>();
    drawerApi.setState({ title: $t('page.finance.deposit.detailTitle') });
    resetSupplementaryData();
    await loadDetail();
  },
});

function resetSupplementaryData() {
  transactionData.value = undefined;
  callbackLogsVisible.value = false;
  callbackLoadFailed.value = false;
  payload.value = '';
  payloadVisible.value = false;
  payloadSequence++;
}

async function loadDetail() {
  const current = deposit.value;
  if (!current) return;
  detailLoading.value = true;
  detailFailed.value = false;
  detail.value = undefined;
  try {
    detail.value = await getAdminDepositDetail(current.transactionNo);
  } catch {
    detailFailed.value = true;
  } finally {
    detailLoading.value = false;
  }
}

async function loadTransactionData() {
  const id = detail.value?.paymentTransactionId;
  if (!id || transactionDataLoading.value) return;
  transactionDataLoading.value = true;
  try {
    const result = await getPaymentTransactionData(id);
    // Drawer 切换记录时，丢弃上一条记录迟到的响应。
    if (detail.value?.paymentTransactionId === id) {
      transactionData.value = result;
    }
  } finally {
    transactionDataLoading.value = false;
  }
}

async function showCallbackLogs() {
  if (callbackLogsVisible.value) return;
  callbackLogsVisible.value = true;
  await nextTick();
  await callbackGridApi.query();
}

async function loadPayload(row: FinanceApi.ProviderCallbackLog) {
  const sequence = ++payloadSequence;
  payloadVisible.value = true;
  payloadLoading.value = true;
  payload.value = '';
  try {
    const result = await getProviderCallbackPayload(row.id);
    if (sequence === payloadSequence) payload.value = result.payload;
  } finally {
    if (sequence === payloadSequence) payloadLoading.value = false;
  }
}
</script>

<template>
  <Drawer class="w-full sm:max-w-5xl">
    <ElAlert
      v-if="detailFailed"
      :title="$t('page.finance.messages.loadFailed')"
      class="finance-record-alert"
      type="error"
    >
      <ElButton @click="loadDetail">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <ElDescriptions
      v-else
      v-loading="detailLoading"
      :column="1"
      border
      class="deposit-detail__descriptions"
      label-width="10rem"
    >
      <ElDescriptionsItem :label="$t('page.finance.fields.transactionStatus')">
        {{ detail?.transactionStatus }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.provider')">
        {{ detail?.provider }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        :label="$t('page.finance.fields.providerChannelCode')"
      >
        {{ detail?.providerChannelCode || '-' }}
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
      <ElDescriptionsItem
        :label="$t('page.finance.paymentTransaction.requestData')"
      >
        <ElButton
          v-if="detail && !transactionData"
          v-access:code="'finance:payment-transaction:data'"
          :loading="transactionDataLoading"
          text
          type="primary"
          @click="loadTransactionData"
        >
          {{ $t('page.finance.paymentTransaction.clickToLoad') }}
        </ElButton>
        <pre v-else-if="transactionData" class="deposit-detail__data">{{
          transactionData.requestData ?? '-'
        }}</pre>
        <span v-else>-</span>
      </ElDescriptionsItem>
      <ElDescriptionsItem
        :label="$t('page.finance.paymentTransaction.responseData')"
      >
        <ElButton
          v-if="detail && !transactionData"
          v-access:code="'finance:payment-transaction:data'"
          :loading="transactionDataLoading"
          text
          type="primary"
          @click="loadTransactionData"
        >
          {{ $t('page.finance.paymentTransaction.clickToLoad') }}
        </ElButton>
        <pre v-else-if="transactionData" class="deposit-detail__data">{{
          transactionData.responseData ?? '-'
        }}</pre>
        <span v-else>-</span>
      </ElDescriptionsItem>
    </ElDescriptions>

    <section class="deposit-detail__callbacks">
      <ElButton
        v-if="!callbackLogsVisible"
        v-access:code="'finance:provider-callback:log'"
        @click="showCallbackLogs"
      >
        {{ $t('page.finance.deposit.callbackLogs') }}
      </ElButton>

      <template v-else>
        <h3>{{ $t('page.finance.deposit.callbackLogs') }}</h3>
        <ElAlert
          v-if="callbackLoadFailed"
          :title="$t('page.finance.messages.loadFailed')"
          class="finance-record-alert"
          type="error"
        >
          <ElButton @click="callbackGridApi.query">
            {{ $t('page.finance.common.retry') }}
          </ElButton>
        </ElAlert>
        <CallbackGrid>
          <template #paymentType="{ row }">
            {{
              row.paymentType
                ? $t(
                    `page.finance.paymentSubTransactionTypes.${row.paymentType}`,
                  )
                : '-'
            }}
          </template>
          <template #outcome="{ row }">
            {{
              row.outcome
                ? $t(
                    `page.finance.paymentSubTransactionOutcomes.${row.outcome}`,
                  )
                : '-'
            }}
          </template>
          <template #action="{ row }">
            <VbenTableAction
              :actions="[
                {
                  auth: 'finance:provider-callback:payload',
                  text: $t('page.finance.deposit.payload'),
                  onClick: () => loadPayload(row),
                },
              ]"
              align="center"
            />
          </template>
        </CallbackGrid>

        <section v-if="payloadVisible" class="deposit-detail__payload">
          <h3>{{ $t('page.finance.deposit.payload') }}</h3>
          <pre v-loading="payloadLoading" class="deposit-detail__data">{{
            payload
          }}</pre>
        </section>
      </template>
    </section>
  </Drawer>
</template>

<style scoped>
.deposit-detail__callbacks,
.deposit-detail__payload {
  margin-top: 1rem;
}

.deposit-detail__descriptions :deep(.el-descriptions__table) {
  table-layout: fixed;
}

.deposit-detail__data {
  box-sizing: border-box;
  width: 100%;
  min-width: 0;
  max-width: 100%;
  max-height: 18rem;
  padding: 0.75rem;
  margin: 0;
  overflow: auto;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  background: var(--el-fill-color-light);
}
</style>
