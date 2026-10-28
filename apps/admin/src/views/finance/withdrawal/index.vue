<script setup lang="ts">
import type { WithdrawalBatchOperation } from './batch';
import type { WithdrawalOperation } from './operation';

import type {
  VxeTableGridColumns,
  VxeTableGridOptions,
} from '#/adapter/vxe-table';
import type { FinanceApi } from '#/api';

import { ref, watch } from 'vue';

import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElMessage,
  ElMessageBox,
  ElTag,
} from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { approveWithdrawal, getAdminWithdrawalPage } from '#/api';
import { $t } from '#/locales';

import { toUtcRange } from '../../query';
import { withdrawalStatusMessageKeys } from '../message-keys';
import {
  isWithdrawalBatchEligible,
  isWithdrawalBatchStatusEligible,
} from './batch';
import { useColumns, useGridFormSchema } from './data';
import Batch from './modules/batch.vue';
import Detail from './modules/detail.vue';
import Operation from './modules/operation.vue';
import Recipient from './modules/recipient.vue';
import TransferInitiation from './modules/transfer-initiation.vue';

import '../alert.css';

const loadFailed = ref(false);
const operatingIds = ref(new Set<string>());
const batchMode = ref<WithdrawalBatchOperation>();
const selectedRows = ref<FinanceApi.Withdrawal[]>([]);
let preserveBatchSelectionForNextQuery = false;

function createWithdrawalColumns(
  batchSelectionVisible = false,
): VxeTableGridColumns<FinanceApi.Withdrawal> {
  return [
    {
      field: 'batchSelection',
      type: 'checkbox',
      visible: batchSelectionVisible,
      width: 52,
    },
    ...(useColumns() ?? []),
  ];
}

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});
const [OperationDrawer, operationDrawerApi] = useVbenDrawer({
  connectedComponent: Operation,
  destroyOnClose: true,
});
const [RecipientDrawer, recipientDrawerApi] = useVbenDrawer({
  connectedComponent: Recipient,
  destroyOnClose: true,
});
const [TransferInitiationDrawer, transferInitiationDrawerApi] = useVbenDrawer({
  connectedComponent: TransferInitiation,
  destroyOnClose: true,
});
const [BatchDrawer, batchDrawerApi] = useVbenDrawer({
  connectedComponent: Batch,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<FinanceApi.Withdrawal>({
  formOptions: {
    commonConfig: { labelWidth: 120 },
    schema: useGridFormSchema(),
    submitOnChange: false,
    collapsed: true,
  },
  gridOptions: {
    checkboxConfig: {
      checkMethod: ({ row }) =>
        Boolean(
          batchMode.value && isWithdrawalBatchEligible(batchMode.value, row),
        ),
      highlight: true,
      reserve: true,
    },
    columns: createWithdrawalColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          const preserveBatchSelection = preserveBatchSelectionForNextQuery;
          preserveBatchSelectionForNextQuery = false;
          if (!preserveBatchSelection) exitBatchMode();
          loadFailed.value = false;
          const filters = trimToNull({
            amountMax: args.amountMax,
            amountMin: args.amountMin,
            dialCode: args.dialCode,
            phone: args.phone,
            transactionNo: args.transactionNo,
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
  } as VxeTableGridOptions<FinanceApi.Withdrawal>,
  gridEvents: {
    checkboxAll: syncBatchSelection,
    checkboxChange: syncBatchSelection,
    pageChange: preserveBatchSelectionOnPageChange,
  },
});

watch(
  () => Boolean(batchMode.value),
  (visible) =>
    gridApi.setGridOptions({ columns: createWithdrawalColumns(visible) }),
);

function syncBatchSelection() {
  const records = [
    ...gridApi.grid.getCheckboxReserveRecords(),
    ...gridApi.grid.getCheckboxRecords(),
  ];
  selectedRows.value = [
    ...new Map(records.map((row) => [row.id, row])).values(),
  ];
}

function preserveBatchSelectionOnPageChange() {
  preserveBatchSelectionForNextQuery = Boolean(batchMode.value);
}

function enterBatchMode(operation: WithdrawalBatchOperation) {
  exitBatchMode();
  batchMode.value = operation;
  selectedRows.value = [];
}

function exitBatchMode() {
  if (!batchMode.value) return;
  gridApi.grid.clearCheckboxRow();
  gridApi.grid.clearCheckboxReserve();
  batchMode.value = undefined;
  selectedRows.value = [];
}

function openBatchConfirmation() {
  if (!batchMode.value || selectedRows.value.length === 0) return;
  batchDrawerApi
    .setData({
      operation: batchMode.value,
      withdrawals: [...selectedRows.value],
    })
    .open();
}

function onBatchComplete() {
  exitBatchMode();
  void gridApi.query();
}

function onDetail(row: FinanceApi.Withdrawal) {
  detailDrawerApi.setData(row).open();
}

async function onApprove(row: FinanceApi.Withdrawal) {
  if (row.status !== 'PENDING') return;
  if (!(await confirmAction('page.finance.withdrawal.approve'))) return;
  await runOperation(row.id, () => approveWithdrawal(row.id));
}

function onReject(row: FinanceApi.Withdrawal) {
  if (row.status !== 'PENDING' && row.status !== 'APPROVED') return;
  openOperation(row, 'reject');
}

function onInitiateTransfer(row: FinanceApi.Withdrawal) {
  if (row.status !== 'APPROVED' && row.status !== 'TRANSFER_RETRY_PENDING')
    return;
  transferInitiationDrawerApi.setData(row).open();
}

function onRetryTransfer(row: FinanceApi.Withdrawal) {
  if (row.status !== 'TRANSFER_INITIATING') return;
  if (!row.transactionNo) {
    ElMessage.error(
      $t('page.finance.withdrawal.retryTransferTransactionMissing'),
    );
    return;
  }
  openOperation(row, 'retry');
}

function onReconcileTransfer(
  row: FinanceApi.Withdrawal,
  outcome: 'acknowledged' | 'failed' | 'succeeded',
) {
  if (row.status !== 'TRANSFER_INITIATING' && row.status !== 'TRANSFERRING')
    return;
  openOperation(row, outcome);
}

function openOperation(
  row: FinanceApi.Withdrawal,
  operation: WithdrawalOperation,
) {
  operationDrawerApi.setData({ operation, withdrawal: row }).open();
}

function onTerminateTransfer(row: FinanceApi.Withdrawal) {
  if (row.status !== 'TRANSFER_RETRY_PENDING') return;
  openOperation(row, 'terminate');
}

function onEditRecipient(row: FinanceApi.Withdrawal) {
  if (
    row.status !== 'PENDING' &&
    row.status !== 'APPROVED' &&
    row.status !== 'TRANSFER_RETRY_PENDING'
  )
    return;
  recipientDrawerApi.setData(row).open();
}

function onEditRemark(row: FinanceApi.Withdrawal) {
  openOperation(row, 'remark');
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

async function confirmAction(
  key: string,
  messageKey?: string,
  messageParams?: Record<string, string>,
) {
  try {
    const message = messageParams
      ? $t(messageKey ?? 'page.finance.messages.actionConfirm', messageParams)
      : $t(messageKey ?? 'page.finance.messages.actionConfirm');
    await ElMessageBox.confirm(message, $t(key), { type: 'warning' });
    return true;
  } catch {
    return false;
  }
}

function statusType(status: FinanceApi.WithdrawalStatus) {
  if (status === 'PAID') return 'success';
  if (status === 'REJECTED' || status === 'TRANSFER_FAILED') return 'danger';
  if (status === 'APPROVED') return 'primary';
  if (status === 'TRANSFER_RETRY_PENDING') return 'danger';
  return 'warning';
}

function onRetry() {
  void gridApi.query();
}

function onDrawerSuccess() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height class="withdrawal-list">
    <DetailDrawer />
    <OperationDrawer @refresh="onDrawerSuccess" @success="onDrawerSuccess" />
    <RecipientDrawer @success="onDrawerSuccess" />
    <TransferInitiationDrawer
      @refresh="onDrawerSuccess"
      @success="onDrawerSuccess"
    />
    <BatchDrawer @complete="onBatchComplete" />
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

    <Grid :table-title="$t('page.finance.withdrawal.title')">
      <template #toolbar-tools>
        <template v-if="!batchMode">
          <VbenButton
            v-access:code="'finance:withdrawal:approve'"
            class="withdrawal-list__batch-entry withdrawal-list__batch-entry--approve shadow-none"
            size="sm"
            variant="outline"
            @click="enterBatchMode('approve')"
          >
            {{ $t('page.finance.withdrawal.batch.action.approve') }}
          </VbenButton>
          <VbenButton
            v-access:code="'finance:withdrawal:reject'"
            class="withdrawal-list__batch-entry withdrawal-list__batch-entry--reject shadow-none"
            size="sm"
            variant="outline"
            @click="enterBatchMode('reject')"
          >
            {{ $t('page.finance.withdrawal.batch.action.reject') }}
          </VbenButton>
          <VbenButton
            v-access:code="'finance:withdrawal:transfer'"
            class="withdrawal-list__batch-entry withdrawal-list__batch-entry--transfer shadow-none"
            size="sm"
            variant="outline"
            @click="enterBatchMode('transfer')"
          >
            {{ $t('page.finance.withdrawal.batch.action.transfer') }}
          </VbenButton>
        </template>
        <div v-else class="withdrawal-list__batch-toolbar">
          <span class="withdrawal-list__batch-mode">
            {{ $t(`page.finance.withdrawal.batch.mode.${batchMode}`) }}
          </span>
          <span class="withdrawal-list__batch-selected">
            {{
              $t('page.finance.withdrawal.batch.selected', {
                count: selectedRows.length,
              })
            }}
          </span>
          <VbenButton
            class="withdrawal-list__batch-action shadow-none"
            size="sm"
            :disabled="selectedRows.length === 0"
            @click="openBatchConfirmation"
          >
            {{ $t('page.finance.withdrawal.batch.next') }}
          </VbenButton>
          <VbenButton
            class="withdrawal-list__batch-action shadow-none"
            size="sm"
            variant="outline"
            @click="exitBatchMode"
          >
            {{ $t('page.finance.withdrawal.batch.cancel') }}
          </VbenButton>
        </div>
      </template>
      <template #customer="{ row }">
        +{{ row.dialCode }} {{ row.phone }}
      </template>

      <template #bankAccount="{ row }">
        <div>{{ row.bankName }}</div>
        <div>{{ row.accountNumber }}</div>
        <div>{{ row.accountHolder }}</div>
        <ElTag
          v-if="
            batchMode === 'transfer' &&
            isWithdrawalBatchStatusEligible('transfer', row.status) &&
            !row.transferChannelAvailable
          "
          class="withdrawal-list__channel-unavailable"
          size="small"
          type="warning"
        >
          {{ $t('page.finance.withdrawal.batch.channelUnavailable') }}
        </ElTag>
      </template>

      <template #status="{ row }">
        <ElTag :type="statusType(row.status)">
          {{ $t(withdrawalStatusMessageKeys[row.status]) }}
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
              ifShow:
                row.status === 'APPROVED' ||
                row.status === 'TRANSFER_RETRY_PENDING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.initiateTransfer'),
              onClick: () => onInitiateTransfer(row),
            },
            {
              auth: 'finance:withdrawal:transfer',
              disabled: !row.transactionNo,
              ifShow: row.status === 'TRANSFER_INITIATING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.retryTransfer'),
              tooltip: !row.transactionNo
                ? $t('page.finance.withdrawal.retryTransferTransactionMissing')
                : undefined,
              onClick: () => onRetryTransfer(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:withdrawal:transfer-acknowledged',
              ifShow: row.status === 'TRANSFER_INITIATING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.confirmTransferAcknowledged'),
              onClick: () => onReconcileTransfer(row, 'acknowledged'),
            },
            {
              auth: 'finance:withdrawal:transfer-succeeded',
              ifShow:
                row.status === 'TRANSFER_INITIATING' ||
                row.status === 'TRANSFERRING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.confirmTransferSucceeded'),
              onClick: () => onReconcileTransfer(row, 'succeeded'),
            },
            {
              auth: 'finance:withdrawal:transfer-failed',
              ifShow:
                row.status === 'TRANSFER_INITIATING' ||
                row.status === 'TRANSFERRING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.confirmTransferFailed'),
              onClick: () => onReconcileTransfer(row, 'failed'),
            },
            {
              auth: 'finance:withdrawal:recipient',
              ifShow:
                row.status === 'PENDING' ||
                row.status === 'APPROVED' ||
                row.status === 'TRANSFER_RETRY_PENDING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.editRecipient'),
              onClick: () => onEditRecipient(row),
            },
            {
              auth: 'finance:withdrawal:terminate',
              ifShow: row.status === 'TRANSFER_RETRY_PENDING',
              loading: operatingIds.has(row.id),
              text: $t('page.finance.withdrawal.terminateTransfer'),
              onClick: () => onTerminateTransfer(row),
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
  </Page>
</template>

<style scoped>
.withdrawal-list__channel-unavailable {
  margin-top: 0.375rem;
}

.withdrawal-list__batch-mode {
  font-weight: 600;
}

.withdrawal-list__batch-entry {
  color: var(--withdrawal-list-batch-tone);
  background: color-mix(
    in srgb,
    var(--withdrawal-list-batch-tone) 8%,
    hsl(var(--background))
  );
  border-color: color-mix(
    in srgb,
    var(--withdrawal-list-batch-tone) 48%,
    hsl(var(--border))
  );
}

.withdrawal-list__batch-entry + .withdrawal-list__batch-entry {
  margin-inline-start: 0.5rem;
}

.withdrawal-list__batch-entry:hover {
  color: var(--withdrawal-list-batch-tone);
  background: color-mix(
    in srgb,
    var(--withdrawal-list-batch-tone) 14%,
    hsl(var(--background))
  );
  border-color: color-mix(
    in srgb,
    var(--withdrawal-list-batch-tone) 70%,
    hsl(var(--border))
  );
}

.withdrawal-list__batch-entry--approve {
  --withdrawal-list-batch-tone: #10b981;
}

.withdrawal-list__batch-entry--reject {
  --withdrawal-list-batch-tone: #f43f5e;
}

.withdrawal-list__batch-entry--transfer {
  --withdrawal-list-batch-tone: #3b82f6;
}

.withdrawal-list__batch-toolbar {
  display: flex;
  gap: 0.5rem;
  align-items: center;
}

.withdrawal-list__batch-selected {
  margin-right: 0.25rem;
  font-size: 0.8125rem;
  font-weight: 500;
  color: hsl(var(--muted-foreground));
}

.withdrawal-list__batch-action {
  min-width: 4rem;
  height: 2rem;
}
</style>
