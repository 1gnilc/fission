<script setup lang="ts">
import type {
  ReasonConfirmationData,
  RecipientData,
  RemarkData,
  TransferAcknowledgementData,
  TransferInitiationData,
  TransferReconciliationData,
  TransferRetryData,
  WithdrawalDetailData,
} from './drawer-contracts';

import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { WithdrawalApi } from '#/api/finance';

import { ref } from 'vue';

import { Page, useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElMessage,
  ElMessageBox,
  ElTag,
} from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  approveWithdrawal,
  confirmWithdrawalTransferFailed,
  confirmWithdrawalTransferSucceeded,
  getAdminWithdrawalPage,
  rejectWithdrawal,
  terminateWithdrawalTransfer,
} from '#/api/finance';
import { $t } from '#/locales';

import { withdrawalStatusMessageKeys } from '../message-keys';
import {
  canEditRecipient,
  canReconcileTransfer,
  canRejectWithdrawal,
  canStartTransferAttempt,
} from './action-availability';
import Detail from './components/detail.vue';
import ReasonConfirmation from './components/reason-confirmation.vue';
import Recipient from './components/recipient.vue';
import Remark from './components/remark.vue';
import TransferAcknowledgement from './components/transfer-acknowledgement.vue';
import TransferInitiation from './components/transfer-initiation.vue';
import TransferReconciliation from './components/transfer-reconciliation.vue';
import TransferRetry from './components/transfer-retry.vue';
import { useColumns, useGridFormSchema } from './data';
import { toWithdrawalQuery } from './query';

const loadFailed = ref(false);
const approvingIds = ref(new Set<string>());

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});
const [ReasonConfirmationDrawer, reasonConfirmationDrawerApi] = useVbenDrawer({
  connectedComponent: ReasonConfirmation,
  destroyOnClose: true,
});
const [TransferAcknowledgementDrawer, transferAcknowledgementDrawerApi] =
  useVbenDrawer({
    connectedComponent: TransferAcknowledgement,
    destroyOnClose: true,
  });
const [TransferReconciliationDrawer, transferReconciliationDrawerApi] =
  useVbenDrawer({
    connectedComponent: TransferReconciliation,
    destroyOnClose: true,
  });
const [TransferRetryDrawer, transferRetryDrawerApi] = useVbenDrawer({
  connectedComponent: TransferRetry,
  destroyOnClose: true,
});
const [RemarkDrawer, remarkDrawerApi] = useVbenDrawer({
  connectedComponent: Remark,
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

const [Grid, gridApi] = useVbenVxeGrid<WithdrawalApi.WithdrawalRecord>({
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
          try {
            const result = await getAdminWithdrawalPage(
              toWithdrawalQuery(args, page),
            );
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
  } as VxeTableGridOptions<WithdrawalApi.WithdrawalRecord>,
});

function onDetail(row: WithdrawalApi.WithdrawalRecord) {
  detailDrawerApi
    .setData({ withdrawalId: row.id } satisfies WithdrawalDetailData)
    .open();
}

async function onApprove(row: WithdrawalApi.WithdrawalRecord) {
  if (row.status !== 'PENDING') return;
  try {
    await ElMessageBox.confirm(
      $t('finance.messages.actionConfirm'),
      $t('finance.withdrawal.approve'),
      { type: 'warning' },
    );
  } catch {
    return;
  }
  const { id } = row;
  // 仅隔离当前页面同一行的重复提交；其他管理员并发审批仍由 Server 的状态检查裁决。
  if (approvingIds.value.has(id)) return;
  approvingIds.value = new Set(approvingIds.value).add(id);
  try {
    await approveWithdrawal(id);
    ElMessage.success($t('finance.messages.saved'));
    await gridApi.query();
  } finally {
    const remaining = new Set(approvingIds.value);
    remaining.delete(id);
    approvingIds.value = remaining;
  }
}

function onReject(row: WithdrawalApi.WithdrawalRecord) {
  if (!canRejectWithdrawal(row.status)) return;
  const { id } = row;
  reasonConfirmationDrawerApi
    .setData({
      withdrawal: { ...row },
      title: $t('finance.withdrawal.reject'),
      impact: $t('finance.withdrawal.rejectImpact', { id }),
      reasonLabel: $t('finance.withdrawal.rejectionReason'),
      submit: (reason) => rejectWithdrawal(id, reason),
    } satisfies ReasonConfirmationData)
    .open();
}

function onInitiateTransfer(row: WithdrawalApi.WithdrawalRecord) {
  if (!canStartTransferAttempt(row.status)) return;
  transferInitiationDrawerApi
    .setData({ ...row } satisfies TransferInitiationData)
    .open();
}

/** 以当前观察到的尝试编号打开重试操作；缺失编号时不能改为重试其他尝试。 */
function onRetryTransfer(row: WithdrawalApi.WithdrawalRecord) {
  if (row.status !== 'TRANSFER_INITIATING') return;
  const { transactionNo } = row;
  if (!transactionNo) {
    ElMessage.error($t('finance.withdrawal.retryTransferTransactionMissing'));
    return;
  }
  transferRetryDrawerApi
    .setData({
      withdrawal: { ...row, transactionNo },
    } satisfies TransferRetryData)
    .open();
}

function onConfirmTransferAcknowledged(row: WithdrawalApi.WithdrawalRecord) {
  // Server 也允许 TRANSFERRING 状态重复确认已受理；页面在该状态隐藏入口，避免无意义操作。
  if (!canReconcileTransfer(row.status)) return;
  transferAcknowledgementDrawerApi
    .setData({
      withdrawal: { ...row },
    } satisfies TransferAcknowledgementData)
    .open();
}

/** 固定打开抽屉时的提现与尝试编号，避免列表刷新后把人工确认转移到另一笔尝试。 */
function onConfirmTransferSucceeded(row: WithdrawalApi.WithdrawalRecord) {
  if (!canReconcileTransfer(row.status)) return;
  const { id, transactionNo } = row;
  transferReconciliationDrawerApi
    .setData({
      withdrawal: { ...row },
      title: $t('finance.withdrawal.confirmTransferSucceeded'),
      impact: $t('finance.withdrawal.confirmTransferSucceededImpact'),
      submit: (reason) =>
        confirmWithdrawalTransferSucceeded(id, transactionNo ?? '', reason),
    } satisfies TransferReconciliationData)
    .open();
}

/** 提交当前观察到的尝试失败结果；尝试归属和状态转换由 Server 再次校验。 */
function onConfirmTransferFailed(row: WithdrawalApi.WithdrawalRecord) {
  if (!canReconcileTransfer(row.status)) return;
  const { id, transactionNo } = row;
  transferReconciliationDrawerApi
    .setData({
      withdrawal: { ...row },
      title: $t('finance.withdrawal.confirmTransferFailed'),
      impact: $t('finance.withdrawal.confirmTransferFailedImpact'),
      submit: (reason) =>
        confirmWithdrawalTransferFailed(id, transactionNo ?? '', reason),
    } satisfies TransferReconciliationData)
    .open();
}

function onTerminateTransfer(row: WithdrawalApi.WithdrawalRecord) {
  if (row.status !== 'TRANSFER_RETRY_PENDING') return;
  const { id } = row;
  reasonConfirmationDrawerApi
    .setData({
      withdrawal: { ...row },
      title: $t('finance.withdrawal.terminateTransfer'),
      impact: $t('finance.withdrawal.terminateTransferImpact', { id }),
      reasonLabel: $t('finance.withdrawal.terminationReason'),
      submit: (reason) => terminateWithdrawalTransfer(id, reason),
    } satisfies ReasonConfirmationData)
    .open();
}

function onEditRecipient(row: WithdrawalApi.WithdrawalRecord) {
  if (!canEditRecipient(row.status)) return;
  recipientDrawerApi.setData({ ...row } satisfies RecipientData).open();
}

function onEditRemark(row: WithdrawalApi.WithdrawalRecord) {
  remarkDrawerApi
    .setData({
      withdrawal: { ...row },
    } satisfies RemarkData)
    .open();
}

function statusType(status: WithdrawalApi.WithdrawalStatus) {
  if (status === 'PAID') return 'success';
  if (
    status === 'REJECTED' ||
    status === 'TRANSFER_FAILED' ||
    status === 'TRANSFER_RETRY_PENDING'
  )
    return 'danger';
  if (status === 'APPROVED') return 'primary';
  return 'warning';
}

function refreshWithdrawals() {
  void gridApi.query();
}
</script>

<template>
  <Page auto-content-height>
    <DetailDrawer />
    <ReasonConfirmationDrawer @success="refreshWithdrawals" />
    <TransferAcknowledgementDrawer @success="refreshWithdrawals" />
    <TransferReconciliationDrawer @success="refreshWithdrawals" />
    <TransferRetryDrawer
      @refresh="refreshWithdrawals"
      @success="refreshWithdrawals"
    />
    <RemarkDrawer @success="refreshWithdrawals" />
    <RecipientDrawer @success="refreshWithdrawals" />
    <TransferInitiationDrawer
      @refresh="refreshWithdrawals"
      @success="refreshWithdrawals"
    />
    <ElAlert
      v-if="loadFailed"
      :title="$t('finance.messages.loadFailed')"
      type="error"
      show-icon
    >
      <ElButton @click="refreshWithdrawals">
        {{ $t('finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <Grid :table-title="$t('finance.withdrawal.title')">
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
          {{ $t(withdrawalStatusMessageKeys[row.status]) }}
        </ElTag>
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              text: $t('finance.common.detail'),
              onClick: () => onDetail(row),
            },
            {
              auth: 'finance:withdrawal:approve',
              ifShow: row.status === 'PENDING',
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.approve'),
              onClick: () => onApprove(row),
            },
            {
              auth: 'finance:withdrawal:reject',
              ifShow: canRejectWithdrawal(row.status),
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.reject'),
              onClick: () => onReject(row),
            },
            {
              auth: 'finance:withdrawal:transfer',
              ifShow: canStartTransferAttempt(row.status),
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.initiateTransfer'),
              onClick: () => onInitiateTransfer(row),
            },
            {
              auth: 'finance:withdrawal:transfer',
              disabled: !row.transactionNo,
              ifShow: row.status === 'TRANSFER_INITIATING',
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.retryTransfer'),
              tooltip: !row.transactionNo
                ? $t('finance.withdrawal.retryTransferTransactionMissing')
                : undefined,
              onClick: () => onRetryTransfer(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'finance:withdrawal:transfer-acknowledged',
              ifShow: row.status === 'TRANSFER_INITIATING',
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.confirmTransferAcknowledged'),
              onClick: () => onConfirmTransferAcknowledged(row),
            },
            {
              auth: 'finance:withdrawal:transfer-succeeded',
              ifShow: canReconcileTransfer(row.status),
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.confirmTransferSucceeded'),
              onClick: () => onConfirmTransferSucceeded(row),
            },
            {
              auth: 'finance:withdrawal:transfer-failed',
              ifShow: canReconcileTransfer(row.status),
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.confirmTransferFailed'),
              onClick: () => onConfirmTransferFailed(row),
            },
            {
              auth: 'finance:withdrawal:recipient',
              ifShow: canEditRecipient(row.status),
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.editRecipient'),
              onClick: () => onEditRecipient(row),
            },
            {
              auth: 'finance:withdrawal:terminate',
              ifShow: row.status === 'TRANSFER_RETRY_PENDING',
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.terminateTransfer'),
              onClick: () => onTerminateTransfer(row),
            },
            {
              auth: 'finance:withdrawal:remark',
              loading: approvingIds.has(row.id),
              text: $t('finance.withdrawal.editRemark'),
              onClick: () => onEditRemark(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
