<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type {
  PaymentTransactionApi,
  ProviderCallbackLogApi,
} from '#/api/finance';

import { nextTick, onBeforeUnmount, ref } from 'vue';

import { ElAlert, ElButton, ElPopover } from 'element-plus';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import {
  getPaymentTransactionData,
  getProviderCallbackLogPage,
  getProviderCallbackPayload,
} from '#/api/finance';
import { $t } from '#/locales';

import {
  paymentSubTransactionOutcomeMessageKeys,
  paymentSubTransactionTypeMessageKeys,
} from '../../message-keys';
import { useCallbackColumns } from './data';
import PaymentEvidenceHeading from './payment-evidence-heading.vue';

/** 加载支付发起诊断与服务商回调证据的身份输入。 */
const props = defineProps<{
  /** 支付交易数据库 ID，用于读取该交易的发起请求及响应。 */
  paymentTransactionId: string;
  /** 平台支付交易编号，用于筛选该交易的回调投递证据。 */
  transactionNo: string;
}>();

const transactionData = ref<PaymentTransactionApi.PaymentTransactionData>();
const transactionDataVisible = ref(false);
const transactionDataLoading = ref(false);
const transactionDataLoadFailed = ref(false);
const callbackLogsVisible = ref(false);
const callbackLoadFailed = ref(false);
const callbackLogsLoading = ref(false);
const payloadByLogId = ref<Record<string, string>>({});
const payloadLoadingIds = ref(new Set<string>());
let disposed = false;

onBeforeUnmount(() => {
  disposed = true;
});

const [CallbackGrid, callbackGridApi] =
  useVbenVxeGrid<ProviderCallbackLogApi.ProviderCallbackLog>({
    gridOptions: {
      columns: useCallbackColumns(),
      height: 360,
      pagerConfig: {},
      proxyConfig: {
        autoLoad: false,
        ajax: {
          async query({ page }) {
            callbackLoadFailed.value = false;
            try {
              const result = await getProviderCallbackLogPage({
                currentPage: page.currentPage,
                pageSize: page.pageSize,
                transactionNo: props.transactionNo,
              });
              return { list: result.list, total: result.totalCount };
            } catch (error) {
              if (!disposed) callbackLoadFailed.value = true;
              throw error;
            }
          },
        },
        showLoading: false,
      },
      rowConfig: { height: 56, keyField: 'id' },
      toolbarConfig: { custom: true, zoom: true },
    } as VxeTableGridOptions<ProviderCallbackLogApi.ProviderCallbackLog>,
  });

/** 按需读取发起诊断，并校验交易身份仍匹配；失败时清空旧诊断并显示加载失败，避免旧证据被误认作新结果。 */
async function loadTransactionData() {
  if (transactionDataLoading.value) return;
  const paymentTransactionId = props.paymentTransactionId;
  transactionDataVisible.value = true;
  transactionDataLoading.value = true;
  transactionDataLoadFailed.value = false;
  try {
    const result = await getPaymentTransactionData(paymentTransactionId);
    if (!disposed && props.paymentTransactionId === paymentTransactionId) {
      transactionData.value = result;
    }
  } catch {
    if (!disposed && props.paymentTransactionId === paymentTransactionId) {
      transactionData.value = undefined;
      transactionDataLoadFailed.value = true;
    }
  } finally {
    if (!disposed) transactionDataLoading.value = false;
  }
}

async function showCallbackLogs() {
  if (callbackLogsVisible.value) return;
  callbackLogsVisible.value = true;
  await nextTick();
  if (disposed) return;
  await refreshCallbackLogs();
}

async function refreshCallbackLogs() {
  if (callbackLogsLoading.value) return;
  callbackLogsLoading.value = true;
  try {
    await callbackGridApi.query();
  } catch {
    if (!disposed) {
      callbackLoadFailed.value = true;
      await callbackGridApi.grid.loadData([]);
    }
  } finally {
    if (!disposed) callbackLogsLoading.value = false;
  }
}

/** 按回调日志 ID 分别缓存和锁定载荷请求，同一日志防重而不同日志可并发加载。 */
async function loadPayload(row: ProviderCallbackLogApi.ProviderCallbackLog) {
  if (payloadLoadingIds.value.has(row.id)) return;
  payloadByLogId.value = { ...payloadByLogId.value, [row.id]: '' };
  payloadLoadingIds.value = new Set([...payloadLoadingIds.value, row.id]);
  try {
    const result = await getProviderCallbackPayload(row.id);
    if (disposed) return;
    payloadByLogId.value = {
      ...payloadByLogId.value,
      [row.id]: result.payload,
    };
  } finally {
    if (!disposed) {
      const remaining = new Set(payloadLoadingIds.value);
      remaining.delete(row.id);
      payloadLoadingIds.value = remaining;
    }
  }
}

function payloadFor(logId: string): string {
  return payloadByLogId.value[logId] || '-';
}
</script>

<template>
  <section class="payment-evidence">
    <div class="payment-evidence__synchronous-data">
      <ElButton
        v-if="!transactionDataVisible"
        v-access:code="'finance:payment-transaction:data'"
        :loading="transactionDataLoading"
        text
        type="primary"
        @click="loadTransactionData"
      >
        {{ $t('finance.paymentTransaction.clickToLoad') }}
      </ElButton>
      <template v-else>
        <PaymentEvidenceHeading
          class="payment-evidence__request-heading"
          access-code="finance:payment-transaction:data"
          :loading="transactionDataLoading"
          :title="$t('finance.paymentTransaction.requestData')"
          @refresh="loadTransactionData"
        />
        <pre class="payment-evidence__data">{{
          transactionData?.requestData ?? '-'
        }}</pre>
        <PaymentEvidenceHeading
          class="payment-evidence__response-heading"
          access-code="finance:payment-transaction:data"
          :loading="transactionDataLoading"
          :title="$t('finance.paymentTransaction.responseData')"
          @refresh="loadTransactionData"
        />
        <pre class="payment-evidence__data">{{
          transactionData?.responseData ?? '-'
        }}</pre>
      </template>
      <ElAlert
        v-if="transactionDataLoadFailed"
        :title="$t('finance.messages.loadFailed')"
        class="payment-evidence__alert"
        type="error"
      />
    </div>

    <ElButton
      v-if="!callbackLogsVisible"
      v-access:code="'finance:provider-callback:log'"
      @click="showCallbackLogs"
    >
      {{ $t('finance.paymentTransaction.callbackLogs') }}
    </ElButton>

    <template v-else>
      <PaymentEvidenceHeading
        class="payment-evidence__callback-heading"
        access-code="finance:provider-callback:log"
        :loading="callbackLogsLoading"
        :title="$t('finance.paymentTransaction.callbackLogs')"
        @refresh="refreshCallbackLogs"
      />
      <ElAlert
        v-if="callbackLoadFailed"
        :title="$t('finance.messages.loadFailed')"
        class="payment-evidence__alert"
        type="error"
      >
        <ElButton :loading="callbackLogsLoading" @click="refreshCallbackLogs">
          {{ $t('finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <CallbackGrid class="payment-evidence__callback-grid">
        <template #callbackResult="{ row }">
          <div class="payment-evidence__callback-result">
            <strong :title="row.result">{{ row.result }}</strong>
            <span :title="`HTTP ${row.httpStatus ?? '-'}`">
              HTTP {{ row.httpStatus ?? '-' }}
            </span>
          </div>
        </template>
        <template #paymentResult="{ row }">
          <dl
            class="payment-evidence__pair-list payment-evidence__payment-result"
          >
            <div>
              <dt>{{ $t('finance.fields.paymentType') }}</dt>
              <dd>
                {{
                  row.paymentType
                    ? $t(paymentSubTransactionTypeMessageKeys[row.paymentType])
                    : '-'
                }}
              </dd>
            </div>
            <div>
              <dt>{{ $t('finance.fields.outcome') }}</dt>
              <dd>
                {{
                  row.outcome
                    ? $t(paymentSubTransactionOutcomeMessageKeys[row.outcome])
                    : '-'
                }}
              </dd>
            </div>
          </dl>
        </template>
        <template #paymentReferences="{ row }">
          <dl
            class="payment-evidence__pair-list payment-evidence__payment-references"
          >
            <div>
              <dt>{{ $t('finance.fields.paymentSubTransactionId') }}</dt>
              <dd :title="row.paymentSubTransactionId || '-'">
                {{ row.paymentSubTransactionId || '-' }}
              </dd>
            </div>
            <div>
              <dt>{{ $t('finance.fields.paymentNo') }}</dt>
              <dd :title="row.paymentNo || '-'">{{ row.paymentNo || '-' }}</dd>
            </div>
          </dl>
        </template>
        <template #messageAndAction="{ row }">
          <div class="payment-evidence__message">
            <span
              class="payment-evidence__message-text"
              :title="row.message || '-'"
            >
              {{ row.message || '-' }}
            </span>
            <ElPopover
              placement="left"
              trigger="click"
              width="min(35rem, calc(100vw - 2rem))"
              @show="loadPayload(row)"
            >
              <template #reference>
                <ElButton
                  v-access:code="'finance:provider-callback:payload'"
                  text
                  type="primary"
                >
                  {{ $t('finance.paymentTransaction.payload') }}
                </ElButton>
              </template>
              <pre
                v-loading="payloadLoadingIds.has(row.id)"
                class="payment-evidence__data payment-evidence__payload-popover"
                >{{ payloadFor(row.id) }}</pre>
            </ElPopover>
          </div>
        </template>
      </CallbackGrid>
    </template>
  </section>
</template>

<style scoped>
.payment-evidence {
  display: grid;
  gap: 1rem;
  min-width: 0;
}

.payment-evidence__synchronous-data {
  min-width: 0;
}

.payment-evidence__callback-grid :deep(.vxe-cell) {
  overflow: hidden;
  white-space: normal;
}

.payment-evidence__callback-grid :deep(.vxe-body--column .vxe-cell) {
  padding: 0 0.375rem;
  line-height: 1.25;
}

.payment-evidence__callback-result {
  display: grid;
  gap: 0.125rem;
  min-width: 0;
  overflow-wrap: anywhere;
}

.payment-evidence__callback-result strong,
.payment-evidence__callback-result span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.payment-evidence__pair-list {
  display: grid;
  gap: 0.125rem;
  min-width: 0;
  margin: 0;
}

.payment-evidence__pair-list div {
  display: grid;
  grid-template-columns: minmax(0, auto) minmax(0, 1fr);
  gap: 0.25rem;
  min-width: 0;
  overflow: hidden;
}

.payment-evidence__pair-list dt,
.payment-evidence__pair-list dd {
  min-width: 0;
  margin: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.payment-evidence__pair-list dt::after {
  content: ':';
}

.payment-evidence__message {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 0.25rem;
  align-items: center;
  min-width: 0;
}

.payment-evidence__message-text {
  display: -webkit-box;
  min-width: 0;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow-wrap: anywhere;
}

.payment-evidence__data {
  box-sizing: border-box;
  width: 100%;
  min-width: 0;
  max-width: 100%;
  max-height: 18rem;
  padding: 0.75rem;
  margin: 0;
  overflow: hidden auto;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  background: var(--el-fill-color-light);
}

.payment-evidence__payload-popover {
  max-height: 24rem;
}
</style>
