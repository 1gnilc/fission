<script setup lang="ts">
import type { FinanceApi } from '#/api';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDatePicker,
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
  approveWithdrawal,
  getAdminWithdrawalDetail,
  getAdminWithdrawalPage,
  markWithdrawalPaid,
  markWithdrawalsPaid,
  rejectWithdrawal,
  updateWithdrawalRemark,
} from '#/api';
import { $t } from '#/locales';

interface WithdrawalFilters {
  amountMax: string;
  amountMin: string;
  dialCode: string;
  phone: string;
  status: '' | FinanceApi.WithdrawalStatus;
}

type DateRange = [] | [Date, Date];
const withdrawalStatuses: FinanceApi.WithdrawalStatus[] = [
  'PENDING',
  'APPROVED',
  'REJECTED',
  'PAID',
];

const withdrawals = ref<FinanceApi.Withdrawal[]>([]);
const selected = ref<FinanceApi.Withdrawal[]>([]);
const loading = ref(false);
const loadFailed = ref(false);
const currentPage = ref(1);
const pageSize = ref(20);
const total = ref(0);
const filters = reactive<WithdrawalFilters>({
  amountMax: '',
  amountMin: '',
  dialCode: '',
  phone: '',
  status: '',
});
const appliedRange = ref<DateRange>([]);
const reviewedRange = ref<DateRange>([]);
const paidRange = ref<DateRange>([]);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailFailed = ref(false);
const detail = ref<FinanceApi.Withdrawal>();
const selectedId = ref('');
const operatingIds = ref(new Set<string>());

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const result = await getAdminWithdrawalPage({
      amountMax: optional(filters.amountMax),
      amountMin: optional(filters.amountMin),
      appliedFrom: appliedRange.value[0]?.toISOString(),
      appliedTo: appliedRange.value[1]?.toISOString(),
      currentPage: currentPage.value,
      dialCode: optional(filters.dialCode),
      pageSize: pageSize.value,
      paidFrom: paidRange.value[0]?.toISOString(),
      paidTo: paidRange.value[1]?.toISOString(),
      phone: optional(filters.phone),
      reviewedFrom: reviewedRange.value[0]?.toISOString(),
      reviewedTo: reviewedRange.value[1]?.toISOString(),
      status: filters.status || undefined,
    });
    withdrawals.value = result.list;
    total.value = result.totalCount;
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function search() {
  currentPage.value = 1;
  void load();
}

function reset() {
  Object.assign(filters, {
    amountMax: '',
    amountMin: '',
    dialCode: '',
    phone: '',
    status: '',
  });
  appliedRange.value = [];
  reviewedRange.value = [];
  paidRange.value = [];
  search();
}

async function openDetail(
  row: FinanceApi.Withdrawal | Record<string, unknown>,
) {
  const current = findWithdrawal(row);
  if (!current) return;
  selectedId.value = current.id;
  detailOpen.value = true;
  await loadDetail();
}

async function loadDetail() {
  if (!selectedId.value) return;
  detailLoading.value = true;
  detailFailed.value = false;
  detail.value = undefined;
  try {
    detail.value = await getAdminWithdrawalDetail(selectedId.value);
  } catch {
    detailFailed.value = true;
  } finally {
    detailLoading.value = false;
  }
}

async function approve(row: FinanceApi.Withdrawal | Record<string, unknown>) {
  const current = findWithdrawal(row);
  if (!current) return;
  if (!(await confirmAction('page.finance.withdrawal.approve'))) return;
  await runOperation([current.id], () => approveWithdrawal(current.id));
}

async function reject(row: FinanceApi.Withdrawal | Record<string, unknown>) {
  const current = findWithdrawal(row);
  if (!current) return;
  let result: Awaited<ReturnType<typeof ElMessageBox.prompt>>;
  try {
    result = await ElMessageBox.prompt(
      $t('page.finance.withdrawal.rejectionReason'),
      $t('page.finance.withdrawal.reject'),
      {
        inputPattern: /\S/u,
        inputType: 'textarea',
        type: 'warning',
      },
    );
  } catch {
    return;
  }
  await runOperation([current.id], () =>
    rejectWithdrawal(current.id, result.value.trim()),
  );
}

async function markPaid(row: FinanceApi.Withdrawal | Record<string, unknown>) {
  const current = findWithdrawal(row);
  if (!current) return;
  if (!(await confirmAction('page.finance.withdrawal.paid'))) return;
  await runOperation([current.id], () => markWithdrawalPaid(current.id));
}

async function batchPaid() {
  const approved = selected.value.filter((row) => row.status === 'APPROVED');
  if (approved.length === 0) return;
  if (!(await confirmAction('page.finance.withdrawal.batchPaid'))) return;
  const ids = approved.map((row) => row.id);
  await runOperation(ids, () => markWithdrawalsPaid(ids));
}

async function editRemark(
  row: FinanceApi.Withdrawal | Record<string, unknown>,
) {
  const current = findWithdrawal(row);
  if (!current) return;
  let result: Awaited<ReturnType<typeof ElMessageBox.prompt>>;
  try {
    result = await ElMessageBox.prompt(
      $t('page.finance.withdrawal.remark'),
      $t('page.finance.withdrawal.editRemark'),
      {
        inputType: 'textarea',
        inputValue: current.adminRemark ?? '',
      },
    );
  } catch {
    return;
  }
  await runOperation([current.id], () =>
    updateWithdrawalRemark(current.id, result.value.trim() || null),
  );
}

async function runOperation(ids: string[], operation: () => Promise<unknown>) {
  if (ids.some((id) => operatingIds.value.has(id))) return;
  operatingIds.value = new Set([...operatingIds.value, ...ids]);
  try {
    await operation();
    ElMessage.success($t('page.finance.messages.saved'));
    await load();
  } finally {
    const remaining = new Set(operatingIds.value);
    ids.forEach((id) => remaining.delete(id));
    operatingIds.value = remaining;
  }
}

async function confirmAction(key: string) {
  try {
    await ElMessageBox.confirm(
      $t('page.finance.messages.actionConfirm'),
      $t(key),
      { type: 'warning' },
    );
    return true;
  } catch {
    return false;
  }
}

function optional(value: string) {
  return value.trim() || undefined;
}

function findWithdrawal(row: FinanceApi.Withdrawal | Record<string, unknown>) {
  return withdrawals.value.find((item) => item.id === String(row.id));
}

function onSelectionChange(rows: FinanceApi.Withdrawal[]) {
  selected.value = rows;
}

function statusType(status: FinanceApi.WithdrawalStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'REJECTED') return 'danger';
  if (status === 'APPROVED') return 'primary';
  return 'warning';
}

onMounted(load);
</script>

<template>
  <Page>
    <section class="finance-records">
      <header class="finance-records__header">
        <h1>{{ $t('page.finance.withdrawal.title') }}</h1>
        <ElButton
          v-access:code="'finance:withdrawal:batch-paid'"
          :loading="selected.some((row) => operatingIds.has(row.id))"
          type="primary"
          :disabled="!selected.some((row) => row.status === 'APPROVED')"
          @click="batchPaid"
        >
          {{ $t('page.finance.withdrawal.batchPaid') }}
        </ElButton>
      </header>

      <ElForm class="finance-records__filters" :model="filters" inline>
        <ElFormItem :label="$t('page.finance.fields.dialCode')">
          <ElInput v-model="filters.dialCode" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.phone')">
          <ElInput v-model="filters.phone" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.status')">
          <ElSelect v-model="filters.status" clearable>
            <ElOption
              v-for="status in withdrawalStatuses"
              :key="status"
              :label="$t(`page.finance.withdrawalStatuses.${status}`)"
              :value="status"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.minimum')">
          <ElInput v-model="filters.amountMin" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.maximum')">
          <ElInput v-model="filters.amountMax" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.appliedRange')">
          <ElDatePicker
            v-model="appliedRange"
            :end-placeholder="$t('page.finance.fields.rangeEnd')"
            :start-placeholder="$t('page.finance.fields.rangeStart')"
            type="datetimerange"
          />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.reviewedRange')">
          <ElDatePicker
            v-model="reviewedRange"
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
          :data="withdrawals"
          :empty-text="$t('page.finance.common.empty')"
          row-key="id"
          @selection-change="onSelectionChange"
        >
          <ElTableColumn type="selection" width="48" />
          <ElTableColumn prop="id" label="ID" width="90" />
          <ElTableColumn
            :label="$t('page.finance.fields.customer')"
            min-width="170"
          >
            <template #default="{ row }">
              +{{ row.dialCode }} {{ row.phone }} · {{ row.nickname }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            :label="$t('page.finance.fields.bankAccount')"
            min-width="220"
          >
            <template #default="{ row }">
              {{ row.bankName }} · {{ row.accountNumber }} · {{ row.holder }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            prop="amount"
            :label="$t('page.finance.fields.amount')"
          />
          <ElTableColumn prop="fee" :label="$t('page.finance.fields.fee')" />
          <ElTableColumn
            prop="netAmount"
            :label="$t('page.finance.fields.netAmount')"
          />
          <ElTableColumn :label="$t('page.finance.fields.status')" width="110">
            <template #default="{ row }">
              <ElTag :type="statusType(row.status)">
                {{ $t(`page.finance.withdrawalStatuses.${row.status}`) }}
              </ElTag>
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
            width="330"
          >
            <template #default="{ row }">
              <ElButton link type="primary" @click="openDetail(row)">
                {{ $t('page.finance.common.detail') }}
              </ElButton>
              <ElButton
                v-if="row.status === 'PENDING'"
                v-access:code="'finance:withdrawal:approve'"
                :loading="operatingIds.has(row.id)"
                link
                type="success"
                @click="approve(row)"
              >
                {{ $t('page.finance.withdrawal.approve') }}
              </ElButton>
              <ElButton
                v-if="row.status === 'PENDING'"
                v-access:code="'finance:withdrawal:reject'"
                :loading="operatingIds.has(row.id)"
                link
                type="danger"
                @click="reject(row)"
              >
                {{ $t('page.finance.withdrawal.reject') }}
              </ElButton>
              <ElButton
                v-if="row.status === 'APPROVED'"
                v-access:code="'finance:withdrawal:paid'"
                :loading="operatingIds.has(row.id)"
                link
                type="success"
                @click="markPaid(row)"
              >
                {{ $t('page.finance.withdrawal.paid') }}
              </ElButton>
              <ElButton
                v-access:code="'finance:withdrawal:remark'"
                :loading="operatingIds.has(row.id)"
                link
                @click="editRemark(row)"
              >
                {{ $t('page.finance.withdrawal.editRemark') }}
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
      :title="$t('page.finance.withdrawal.detailTitle')"
      width="min(92vw, 760px)"
    >
      <ElAlert
        v-if="detailFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
      >
        <ElButton v-if="selectedId" @click="loadDetail">
          {{ $t('page.finance.common.retry') }}
        </ElButton>
      </ElAlert>
      <div v-else v-loading="detailLoading" class="finance-records__detail">
        <dl v-if="detail">
          <div>
            <dt>ID</dt>
            <dd>{{ detail.id }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.status') }}</dt>
            <dd>
              {{ $t(`page.finance.withdrawalStatuses.${detail.status}`) }}
            </dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.customer') }}</dt>
            <dd>+{{ detail.dialCode }} {{ detail.phone }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.bankAccount') }}</dt>
            <dd>
              {{ detail.bankName }} · {{ detail.accountNumber }} ·
              {{ detail.holder }}
            </dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.amount') }}</dt>
            <dd>{{ detail.amount }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.fee') }}</dt>
            <dd>{{ detail.fee }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.netAmount') }}</dt>
            <dd>{{ detail.netAmount }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.withdrawal.rejectionReason') }}</dt>
            <dd>{{ detail.rejectionReason || '-' }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.withdrawal.remark') }}</dt>
            <dd>{{ detail.adminRemark || '-' }}</dd>
          </div>
        </dl>
      </div>
    </ElDialog>
  </Page>
</template>

<style scoped>
.finance-records {
  display: grid;
  gap: 1rem;
  padding: 1.5rem;
}

.finance-records__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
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

.finance-records__detail dl {
  display: grid;
  gap: 0;
  margin: 0;
  border: 1px solid var(--el-border-color);
}

.finance-records__detail dl div {
  display: grid;
  grid-template-columns: 12rem minmax(0, 1fr);
  border-bottom: 1px solid var(--el-border-color);
}

.finance-records__detail dt,
.finance-records__detail dd {
  padding: 0.75rem;
  margin: 0;
  overflow-wrap: anywhere;
}

.finance-records__detail dt {
  background: var(--el-fill-color-light);
}
</style>
