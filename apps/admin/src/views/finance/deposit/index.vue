<script setup lang="ts">
import type { FinanceApi } from '#/api';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDatePicker,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import {
  completeAdminDeposit,
  getAdminDepositDetail,
  getAdminDepositPage,
  getCallbackLogPage,
  getCallbackPayload,
  getDepositChannels,
} from '#/api';
import { $t } from '#/locales';

interface DepositFilters {
  channelId: string;
  dialCode: string;
  phone: string;
  principalMax: string;
  principalMin: string;
  source: '' | FinanceApi.DepositSource;
  status: '' | FinanceApi.DepositStatus;
  txnId: string;
}

type DateRange = [] | [Date, Date];
const depositStatuses: FinanceApi.DepositStatus[] = [
  'PENDING',
  'PAID',
  'CANCELLED',
];
const depositSources: FinanceApi.DepositSource[] = ['PROVIDER', 'ADMIN'];

const deposits = ref<FinanceApi.Deposit[]>([]);
const channels = ref<FinanceApi.DepositChannel[]>([]);
const channelLoadFailed = ref(false);
const loading = ref(false);
const loadFailed = ref(false);
const currentPage = ref(1);
const pageSize = ref(20);
const total = ref(0);
const filters = reactive<DepositFilters>({
  channelId: '',
  dialCode: '',
  phone: '',
  principalMax: '',
  principalMin: '',
  source: '',
  status: '',
  txnId: '',
});
const createdRange = ref<DateRange>([]);
const paidRange = ref<DateRange>([]);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailFailed = ref(false);
const detail = ref<FinanceApi.DepositDetail>();
const selectedDeposit = ref<FinanceApi.Deposit>();
const logsOpen = ref(false);
const logsLoading = ref(false);
const logsFailed = ref(false);
const callbackLogs = ref<FinanceApi.CallbackLog[]>([]);
const logPage = ref(1);
const logTotal = ref(0);
const payloadOpen = ref(false);
const payloadLoading = ref(false);
const payload = ref('');
const completingTxnIds = ref(new Set<string>());

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const result = await getAdminDepositPage({
      channelId: optional(filters.channelId),
      createdFrom: createdRange.value[0]?.toISOString(),
      createdTo: createdRange.value[1]?.toISOString(),
      currentPage: currentPage.value,
      dialCode: optional(filters.dialCode),
      pageSize: pageSize.value,
      paidFrom: paidRange.value[0]?.toISOString(),
      paidTo: paidRange.value[1]?.toISOString(),
      phone: optional(filters.phone),
      principalMax: optional(filters.principalMax),
      principalMin: optional(filters.principalMin),
      source: filters.source || undefined,
      status: filters.status || undefined,
      txnId: optional(filters.txnId),
    });
    deposits.value = result.list;
    total.value = result.totalCount;
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function loadChannels() {
  channelLoadFailed.value = false;
  try {
    channels.value = await getDepositChannels();
  } catch {
    channelLoadFailed.value = true;
  }
}

function search() {
  currentPage.value = 1;
  void load();
}

function reset() {
  Object.assign(filters, {
    channelId: '',
    dialCode: '',
    phone: '',
    principalMax: '',
    principalMin: '',
    source: '',
    status: '',
    txnId: '',
  });
  createdRange.value = [];
  paidRange.value = [];
  search();
}

async function openDetail(row: FinanceApi.Deposit | Record<string, unknown>) {
  const current = findDeposit(row);
  if (!current) return;
  selectedDeposit.value = current;
  detail.value = undefined;
  detailFailed.value = false;
  detailOpen.value = true;
  detailLoading.value = true;
  try {
    detail.value = await getAdminDepositDetail(current.txnId);
  } catch {
    detailFailed.value = true;
  } finally {
    detailLoading.value = false;
  }
}

async function complete(row: FinanceApi.Deposit | Record<string, unknown>) {
  const current = findDeposit(row);
  if (!current) return;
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
  if (completingTxnIds.value.has(current.txnId)) return;
  completingTxnIds.value = new Set(completingTxnIds.value).add(current.txnId);
  try {
    await completeAdminDeposit(current.txnId, result.value.trim());
    ElMessage.success($t('page.finance.messages.saved'));
    await load();
  } finally {
    const remaining = new Set(completingTxnIds.value);
    remaining.delete(current.txnId);
    completingTxnIds.value = remaining;
  }
}

async function openLogs(row: FinanceApi.Deposit | Record<string, unknown>) {
  const current = findDeposit(row);
  if (!current) return;
  selectedDeposit.value = current;
  logPage.value = 1;
  logsOpen.value = true;
  await loadLogs();
}

async function loadLogs() {
  const row = selectedDeposit.value;
  if (!row) return;
  logsLoading.value = true;
  logsFailed.value = false;
  try {
    const result = await getCallbackLogPage({
      currentPage: logPage.value,
      pageSize: 20,
      txnId: row.txnId,
    });
    callbackLogs.value = result.list;
    logTotal.value = result.totalCount;
  } catch {
    logsFailed.value = true;
  } finally {
    logsLoading.value = false;
  }
}

async function openPayload(
  row: FinanceApi.CallbackLog | Record<string, unknown>,
) {
  const current = findLog(row);
  if (!current) return;
  payloadOpen.value = true;
  payloadLoading.value = true;
  payload.value = '';
  try {
    const result = await getCallbackPayload(current.id);
    payload.value = result.rawBody;
  } finally {
    payloadLoading.value = false;
  }
}

function optional(value: string) {
  return value.trim() || undefined;
}

function findDeposit(row: FinanceApi.Deposit | Record<string, unknown>) {
  return deposits.value.find((item) => item.txnId === String(row.txnId));
}

function findLog(row: FinanceApi.CallbackLog | Record<string, unknown>) {
  return callbackLogs.value.find((item) => item.id === String(row.id));
}

function statusType(status: FinanceApi.DepositStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'CANCELLED') return 'info';
  return 'warning';
}

onMounted(() => {
  void Promise.all([load(), loadChannels()]);
});
</script>

<template>
  <Page>
    <section class="finance-records">
      <header class="finance-records__header">
        <h1>{{ $t('page.finance.deposit.title') }}</h1>
      </header>

      <ElForm class="finance-records__filters" :model="filters" inline>
        <ElFormItem :label="$t('page.finance.fields.transactionId')">
          <ElInput v-model="filters.txnId" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.dialCode')">
          <ElInput v-model="filters.dialCode" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.phone')">
          <ElInput v-model="filters.phone" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.status')">
          <ElSelect v-model="filters.status" clearable>
            <ElOption
              v-for="status in depositStatuses"
              :key="status"
              :label="$t(`page.finance.depositStatuses.${status}`)"
              :value="status"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.source')">
          <ElSelect v-model="filters.source" clearable>
            <ElOption
              v-for="source in depositSources"
              :key="source"
              :label="$t(`page.finance.depositSources.${source}`)"
              :value="source"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.channel')">
          <ElSelect v-model="filters.channelId" clearable>
            <ElOption
              v-for="channel in channels"
              :key="channel.id"
              :label="channel.title"
              :value="channel.id"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.minimum')">
          <ElInput v-model="filters.principalMin" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.maximum')">
          <ElInput v-model="filters.principalMax" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.createdRange')">
          <ElDatePicker
            v-model="createdRange"
            :end-placeholder="$t('page.finance.fields.rangeEnd')"
            :start-placeholder="$t('page.finance.fields.rangeStart')"
            type="datetimerange"
          />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.paidRange')">
          <ElDatePicker
            v-model="paidRange"
            :end-placeholder="$t('page.finance.fields.rangeEnd')"
            :start-placeholder="$t('page.finance.fields.rangeStart')"
            type="datetimerange"
          />
        </ElFormItem>
        <ElFormItem>
          <ElButton type="primary" @click="search">
            {{ $t('page.rbacCommon.search') }}
          </ElButton>
          <ElButton @click="reset">{{ $t('page.rbacCommon.reset') }}</ElButton>
        </ElFormItem>
      </ElForm>

      <ElAlert
        v-if="channelLoadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="loadChannels">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
      </ElAlert>
      <template v-else>
        <ElTable
          v-loading="loading"
          :data="deposits"
          :empty-text="$t('page.finance.common.empty')"
          row-key="id"
        >
          <ElTableColumn
            prop="txnId"
            :label="$t('page.finance.fields.transactionId')"
            min-width="190"
          />
          <ElTableColumn
            :label="$t('page.finance.fields.customer')"
            min-width="160"
          >
            <template #default="{ row }">
              +{{ row.dialCode }} {{ row.phone }} · {{ row.nickname }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            prop="channelTitle"
            :label="$t('page.finance.fields.channel')"
          />
          <ElTableColumn
            prop="principal"
            :label="$t('page.finance.fields.principal')"
          />
          <ElTableColumn prop="gift" :label="$t('page.finance.fields.gift')" />
          <ElTableColumn
            prop="credit"
            :label="$t('page.finance.fields.credit')"
          />
          <ElTableColumn :label="$t('page.finance.fields.status')" width="110">
            <template #default="{ row }">
              <ElTag :type="statusType(row.status)">
                {{ $t(`page.finance.depositStatuses.${row.status}`) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn :label="$t('page.finance.fields.source')" width="110">
            <template #default="{ row }">
              {{
                row.source
                  ? $t(`page.finance.depositSources.${row.source}`)
                  : ''
              }}
            </template>
          </ElTableColumn>
          <ElTableColumn :label="$t('page.finance.fields.created')" width="180">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            :label="$t('page.rbacCommon.actions')"
            fixed="right"
            width="250"
          >
            <template #default="{ row }">
              <ElButton link type="primary" @click="openDetail(row)">
                {{ $t('page.finance.common.detail') }}
              </ElButton>
              <ElButton
                v-if="row.status === 'PENDING'"
                v-access:code="'finance:deposit:complete'"
                :loading="completingTxnIds.has(row.txnId)"
                link
                type="warning"
                @click="complete(row)"
              >
                {{ $t('page.finance.deposit.complete') }}
              </ElButton>
              <ElButton
                v-access:code="'finance:deposit:callback-log'"
                link
                @click="openLogs(row)"
              >
                {{ $t('page.finance.deposit.callbackLogs') }}
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
        <ElPagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          class="finance-records__pagination"
          layout="total, sizes, prev, pager, next"
          :total="total"
          @change="load"
        />
      </template>
    </section>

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
        <ElButton v-if="selectedDeposit" @click="openDetail(selectedDeposit)">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <ElDescriptions v-else v-loading="detailLoading" :column="1" border>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.transactionStatus')"
        >
          {{ detail?.transactionStatus }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.gateway')">
          {{ detail?.gateway }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.code')">
          {{ detail?.code }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.payUrl')">
          {{ detail?.payUrl || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.redirectUrl')">
          {{ detail?.redirectUrl }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.callbackUrl')">
          {{ detail?.callbackUrl }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.reason')">
          {{ detail?.adminReason || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>

    <ElDialog
      v-model="logsOpen"
      :title="$t('page.finance.deposit.callbackLogs')"
      width="min(96vw, 1000px)"
    >
      <ElAlert
        v-if="logsFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
      >
        <ElButton @click="loadLogs">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <template v-else>
        <ElTable v-loading="logsLoading" :data="callbackLogs" row-key="id">
          <ElTableColumn
            prop="createTime"
            :label="$t('page.finance.fields.created')"
            width="180"
          >
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            prop="result"
            :label="$t('page.finance.fields.result')"
          />
          <ElTableColumn prop="httpStatus" label="HTTP" width="90" />
          <ElTableColumn prop="clientIp" label="IP" />
          <ElTableColumn
            prop="message"
            :label="$t('page.finance.fields.message')"
            min-width="220"
          />
          <ElTableColumn :label="$t('page.rbacCommon.actions')" width="110">
            <template #default="{ row }">
              <ElButton
                v-access:code="'finance:deposit:callback-payload'"
                link
                type="primary"
                @click="openPayload(row)"
              >
                {{ $t('page.finance.deposit.payload') }}
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
        <ElPagination
          v-model:current-page="logPage"
          layout="total, prev, pager, next"
          :page-size="20"
          :total="logTotal"
          @change="loadLogs"
        />
      </template>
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
.finance-records {
  display: grid;
  gap: 1rem;
  padding: 1.5rem;
}

.finance-records__header h1 {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.finance-records__filters {
  padding: 1rem;
  background: var(--el-fill-color-lighter);
  border-radius: 0.5rem;
}

.finance-records__pagination {
  justify-content: flex-end;
}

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
