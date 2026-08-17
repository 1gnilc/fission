<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { Page } from '@vben/common-ui';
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
  confirmWithdrawalTransferFailed,
  confirmWithdrawalTransferSucceeded,
  getAdminWithdrawalDetail,
  getAdminWithdrawalPage,
  initiateWithdrawalTransfer,
  rejectWithdrawal,
  updateWithdrawalRemark,
} from '#/api';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import { useColumns, useGridFormSchema } from './data';

const loadFailed = ref(false);
const detailOpen = ref(false);
const detailLoading = ref(false);
const detailFailed = ref(false);
const detail = ref<FinanceApi.Withdrawal>();
const selectedId = ref('');
const operatingIds = ref(new Set<string>());

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.Withdrawal>({
  formOptions: {
    schema: useGridFormSchema(),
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
  await runOperation(row.id, () => approveWithdrawal(row.id));
}

async function onReject(row: FinanceApi.Withdrawal) {
  if (row.status !== 'PENDING' && row.status !== 'APPROVED') return;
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
  await runOperation(row.id, () =>
    rejectWithdrawal(row.id, result.value.trim()),
  );
}

async function onInitiateTransfer(row: FinanceApi.Withdrawal) {
  if (row.status !== 'APPROVED') return;
  if (
    !(await confirmAction(
      'page.finance.withdrawal.initiateTransfer',
      'page.finance.withdrawal.initiateTransferImpact',
    ))
  )
    return;
  await runOperation(
    row.id,
    () => initiateWithdrawalTransfer(row.id),
    (result) => {
      if (result.status === 'ACCEPTED') {
        ElMessage.success($t('page.finance.withdrawal.transferAccepted'));
      } else {
        ElMessage.warning($t('page.finance.withdrawal.transferUncertain'));
      }
    },
  );
}

async function onReconcileTransfer(
  row: FinanceApi.Withdrawal,
  outcome: 'failed' | 'succeeded',
) {
  if (row.status !== 'TRANSFERRING') return;
  const title =
    outcome === 'succeeded'
      ? $t('page.finance.withdrawal.confirmTransferSucceeded')
      : $t('page.finance.withdrawal.confirmTransferFailed');
  let result: Awaited<ReturnType<typeof ElMessageBox.prompt>>;
  try {
    result = await ElMessageBox.prompt(
      $t(
        outcome === 'succeeded'
          ? 'page.finance.withdrawal.confirmTransferSucceededImpact'
          : 'page.finance.withdrawal.confirmTransferFailedImpact',
      ),
      title,
      {
        inputPattern: /\S/u,
        inputType: 'textarea',
        type: 'warning',
      },
    );
  } catch {
    return;
  }
  await runOperation(row.id, () =>
    outcome === 'succeeded'
      ? confirmWithdrawalTransferSucceeded(row.id, result.value.trim())
      : confirmWithdrawalTransferFailed(row.id, result.value.trim()),
  );
}

async function onEditRemark(row: FinanceApi.Withdrawal) {
  let result: Awaited<ReturnType<typeof ElMessageBox.prompt>>;
  try {
    result = await ElMessageBox.prompt(
      $t('page.finance.withdrawal.remark'),
      $t('page.finance.withdrawal.editRemark'),
      {
        inputType: 'textarea',
        inputValue: row.remark ?? '',
      },
    );
  } catch {
    return;
  }
  await runOperation(row.id, () =>
    updateWithdrawalRemark(row.id, result.value.trim() || null),
  );
}

async function runOperation<Result>(
  id: string,
  operation: () => Promise<Result>,
  onSuccess?: (result: Result) => void,
) {
  if (operatingIds.value.has(id)) return;
  operatingIds.value = new Set(operatingIds.value).add(id);
  try {
    const result = await operation();
    if (onSuccess) onSuccess(result);
    else ElMessage.success($t('page.finance.messages.saved'));
    await gridApi.query();
  } finally {
    const remaining = new Set(operatingIds.value);
    remaining.delete(id);
    operatingIds.value = remaining;
  }
}

async function confirmAction(key: string, messageKey?: string) {
  try {
    await ElMessageBox.confirm(
      $t(messageKey ?? 'page.finance.messages.actionConfirm'),
      $t(key),
      { type: 'warning' },
    );
    return true;
  } catch {
    return false;
  }
}

function statusType(status: FinanceApi.WithdrawalStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'REJECTED' || status === 'TRANSFER_FAILED') return 'danger';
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
      <template #customer="{ row }">
        +{{ row.dialCode }} {{ row.phone }}
      </template>

      <template #bankAccount="{ row }">
        <div>{{ row.bankName }}</div>
        <div>{{ row.accountNumber }}</div>
        <div>{{ row.accountHolder }}</div>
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
              ifShow: row.status === 'PENDING' || row.status === 'APPROVED',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.reject'),
              onClick: () => onReject(row),
            },
            {
              auth: 'finance:withdrawal:transfer',
              ifShow: row.status === 'APPROVED',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.initiateTransfer'),
              onClick: () => onInitiateTransfer(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:withdrawal:transfer-succeeded',
              ifShow: row.status === 'TRANSFERRING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.confirmTransferSucceeded'),
              onClick: () => onReconcileTransfer(row, 'succeeded'),
            },
            {
              auth: 'finance:withdrawal:transfer-failed',
              ifShow: row.status === 'TRANSFERRING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.confirmTransferFailed'),
              onClick: () => onReconcileTransfer(row, 'failed'),
            },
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
              {{ detail.accountHolder }}
            </dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.provider') }}</dt>
            <dd>{{ detail.provider }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.fields.providerChannelCode') }}</dt>
            <dd>{{ detail.providerChannelCode }}</dd>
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
            <dd>{{ detail.remark || '-' }}</dd>
          </div>
          <div>
            <dt>{{ $t('page.finance.withdrawal.errorMsg') }}</dt>
            <dd>{{ detail.errorMsg || '-' }}</dd>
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
