<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { computed, ref } from 'vue';

import { Page, VbenButton } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDialog,
  ElMessage,
  ElMessageBox,
  ElTag,
} from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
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

import { toUtcRange } from '../../query';
import { useColumns, useGridFormSchema } from './data';

const selected = ref<FinanceApi.Withdrawal[]>([]);
const loadFailed = ref(false);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailFailed = ref(false);
const detail = ref<FinanceApi.Withdrawal>();
const selectedId = ref('');
const operatingIds = ref(new Set<string>());
const hasSelectedApprovedWithdrawal = computed(() =>
  selected.value.some((row) => row.status === 'APPROVED'),
);
const isSelectedWithdrawalOperating = computed(() =>
  selected.value.some((row) => operatingIds.value.has(row.id)),
);

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.Withdrawal>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
  },
  gridEvents: {
    checkboxAll: ({ records }: { records: FinanceApi.Withdrawal[] }) =>
      onSelectionChange(records),
    checkboxChange: ({ records }: { records: FinanceApi.Withdrawal[] }) =>
      onSelectionChange(records),
  },
  gridOptions: {
    checkboxConfig: { reserve: false },
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          loadFailed.value = false;
          const filters = trimToNull({
            amountMax: args.amountMax,
            amountMin: args.amountMin,
            dialCode: args.dialCode,
            phone: args.phone,
          });
          const appliedRange = toUtcRange(args.appliedRange);
          const reviewedRange = toUtcRange(args.reviewedRange);
          const paidRange = toUtcRange(args.paidRange);
          try {
            const result = await getAdminWithdrawalPage({
              amountMax: filters.amountMax,
              amountMin: filters.amountMin,
              appliedFrom: appliedRange.from,
              appliedTo: appliedRange.to,
              currentPage: page.currentPage,
              dialCode: filters.dialCode,
              pageSize: page.pageSize,
              paidFrom: paidRange.from,
              paidTo: paidRange.to,
              phone: filters.phone,
              reviewedFrom: reviewedRange.from,
              reviewedTo: reviewedRange.to,
              status: args.status,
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
  } as VxeTableGridOptions<FinanceApi.Withdrawal>,
});

async function onDetail(row: FinanceApi.Withdrawal) {
  selectedId.value = row.id;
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

async function onApprove(row: FinanceApi.Withdrawal) {
  if (row.status !== 'PENDING') return;
  if (!(await confirmAction('page.finance.withdrawal.approve'))) return;
  await runOperation([row.id], () => approveWithdrawal(row.id));
}

async function onReject(row: FinanceApi.Withdrawal) {
  if (row.status !== 'PENDING') return;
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
  await runOperation([row.id], () =>
    rejectWithdrawal(row.id, result.value.trim()),
  );
}

async function onMarkPaid(row: FinanceApi.Withdrawal) {
  if (row.status !== 'APPROVED') return;
  if (!(await confirmAction('page.finance.withdrawal.paid'))) return;
  await runOperation([row.id], () => markWithdrawalPaid(row.id));
}

async function onBatchPaid() {
  const approved = selected.value.filter((row) => row.status === 'APPROVED');
  if (approved.length === 0) return;
  if (!(await confirmAction('page.finance.withdrawal.batchPaid'))) return;
  const ids = approved.map((row) => row.id);
  await runOperation(ids, () => markWithdrawalsPaid(ids));
}

async function onEditRemark(row: FinanceApi.Withdrawal) {
  let result: Awaited<ReturnType<typeof ElMessageBox.prompt>>;
  try {
    result = await ElMessageBox.prompt(
      $t('page.finance.withdrawal.remark'),
      $t('page.finance.withdrawal.editRemark'),
      {
        inputType: 'textarea',
        inputValue: row.adminRemark ?? '',
      },
    );
  } catch {
    return;
  }
  await runOperation([row.id], () =>
    updateWithdrawalRemark(row.id, result.value.trim() || null),
  );
}

async function runOperation(ids: string[], operation: () => Promise<unknown>) {
  if (ids.some((id) => operatingIds.value.has(id))) return;
  operatingIds.value = new Set([...operatingIds.value, ...ids]);
  try {
    await operation();
    ElMessage.success($t('page.finance.messages.saved'));
    selected.value = [];
    await gridApi.query();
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

function onSelectionChange(rows: FinanceApi.Withdrawal[]) {
  selected.value = rows;
}

function statusType(status: FinanceApi.WithdrawalStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'REJECTED') return 'danger';
  if (status === 'APPROVED') return 'primary';
  return 'warning';
}

function onRetry() {
  void gridApi.query();
}

function onRetryDetail() {
  void loadDetail();
}
</script>

<template>
  <Page auto-content-height>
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

    <Grid :table-title="$t('page.finance.withdrawal.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'finance:withdrawal:batch-paid'"
          size="sm"
          :disabled="!hasSelectedApprovedWithdrawal"
          :loading="isSelectedWithdrawalOperating"
          @click="onBatchPaid"
        >
          {{ $t('page.finance.withdrawal.batchPaid') }}
        </VbenButton>
      </template>

      <template #customer="{ row }">
        +{{ row.dialCode }} {{ row.phone }}
      </template>

      <template #bankAccount="{ row }">
        <div>{{ row.bankName }}</div>
        <div>{{ row.accountNumber }}</div>
        <div>{{ row.holder }}</div>
      </template>

      <template #status="{ row }">
        <ElTag :type="statusType(row.status)">
          {{ $t(`page.finance.withdrawalStatuses.${row.status}`) }}
        </ElTag>
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              text: $t('page.finance.common.detail'),
              onClick: () => onDetail(row),
            },
            {
              auth: 'finance:withdrawal:approve',
              ifShow: row.status === 'PENDING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.approve'),
              onClick: () => onApprove(row),
            },
            {
              auth: 'finance:withdrawal:reject',
              ifShow: row.status === 'PENDING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.reject'),
              onClick: () => onReject(row),
            },
            {
              auth: 'finance:withdrawal:paid',
              ifShow: row.status === 'APPROVED',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.paid'),
              onClick: () => onMarkPaid(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:withdrawal:remark',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.editRemark'),
              onClick: () => onEditRemark(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>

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
        <ElButton @click="onRetryDetail">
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
