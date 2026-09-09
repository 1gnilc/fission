<script setup lang="ts">
import type {
  WithdrawalOperation,
  WithdrawalOperationData,
} from '../operation';

import type { FinanceApi } from '#/api';

import { computed, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElInput,
  ElMessage,
} from 'element-plus';

import {
  confirmWithdrawalTransferAcknowledged,
  confirmWithdrawalTransferFailed,
  confirmWithdrawalTransferSucceeded,
  queryAdminWithdrawalTransferOrder,
  rejectWithdrawal,
  retryWithdrawalTransfer,
  terminateWithdrawalTransfer,
  updateWithdrawalRemark,
} from '#/api';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import { transferOrderStatusMessageKeys } from '../../message-keys';

const emit = defineEmits<{ refresh: []; success: [] }>();

const data = ref<WithdrawalOperationData>();
const reason = ref('');
const initialReason = ref('');
const queryResult = ref<FinanceApi.TransferOrderQueryResult>();
const querying = ref(false);
const validationError = ref('');
const saved = ref(false);
const forceClose = ref(false);

const operation = computed(() => data.value?.operation);
const canQueryTransfer = computed(() =>
  ['acknowledged', 'failed', 'retry', 'succeeded'].includes(
    operation.value ?? '',
  ),
);
const reasonRequired = computed(
  () =>
    operation.value !== 'retry' &&
    operation.value !== 'remark' &&
    operation.value !== 'reject',
);
const impact = computed(() => {
  const current = data.value;
  if (!current) return '';
  if (current.operation === 'retry') {
    return $t('page.finance.withdrawal.retryTransferImpact', {
      transactionNo: current.withdrawal.transactionNo ?? '-',
    });
  }
  if (current.operation === 'succeeded') {
    return $t('page.finance.withdrawal.confirmTransferSucceededImpact');
  }
  if (current.operation === 'failed') {
    return $t('page.finance.withdrawal.confirmTransferFailedImpact');
  }
  if (current.operation === 'acknowledged') {
    return $t('page.finance.withdrawal.confirmTransferAcknowledgedImpact');
  }
  if (current.operation === 'terminate') {
    return $t('page.finance.withdrawal.terminateTransferImpact', {
      id: current.withdrawal.id,
    });
  }
  if (current.operation === 'reject') {
    return $t('page.finance.withdrawal.rejectImpact', {
      id: current.withdrawal.id,
    });
  }
  return '';
});
const reasonPlaceholder = computed(() =>
  operation.value === 'reject'
    ? $t('page.finance.withdrawal.rejectionReasonOptional')
    : $t('page.finance.fields.reason'),
);

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  async onBeforeClose() {
    if (saved.value || forceClose.value) return true;
    return confirmDrawerClose(reason.value !== initialReason.value);
  },
  async onConfirm() {
    const current = data.value;
    if (!current) return;
    if (!validateReason(reason.value)) return;

    drawerApi.lock();
    try {
      await execute(current, reason.value);
      saved.value = true;
      ElMessage.success($t('page.finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } catch (error) {
      if (current.operation === 'retry') {
        // 重试结果不确定时以服务端状态为准，关闭当前 Drawer 后刷新列表。
        forceClose.value = true;
        await drawerApi.close();
        emit('refresh');
      }
      throw error;
    } finally {
      forceClose.value = false;
      drawerApi.unlock();
    }
  },
  onOpenChange(open) {
    if (!open) {
      data.value = undefined;
      return;
    }
    data.value = drawerApi.getData<WithdrawalOperationData>();
    reason.value =
      data.value.operation === 'remark'
        ? (data.value.withdrawal.remark ?? '')
        : '';
    initialReason.value = reason.value;
    queryResult.value = undefined;
    validationError.value = '';
    saved.value = false;
    const title = operationTitle(data.value.operation);
    drawerApi.setState({ confirmText: title, title });
  },
});

function operationTitle(value: WithdrawalOperation) {
  if (value === 'retry') return $t('page.finance.withdrawal.retryTransfer');
  if (value === 'succeeded')
    return $t('page.finance.withdrawal.confirmTransferSucceeded');
  if (value === 'failed')
    return $t('page.finance.withdrawal.confirmTransferFailed');
  if (value === 'acknowledged')
    return $t('page.finance.withdrawal.confirmTransferAcknowledged');
  if (value === 'reject') return $t('page.finance.withdrawal.reject');
  if (value === 'terminate')
    return $t('page.finance.withdrawal.terminateTransfer');
  return $t('page.finance.withdrawal.editRemark');
}

function validateReason(value: string) {
  if (
    (reasonRequired.value && !value) ||
    [...value].length > 500 ||
    value !== value.trim()
  ) {
    validationError.value = $t(
      'page.finance.withdrawal.operationReasonInvalid',
    );
    return false;
  }
  validationError.value = '';
  return true;
}

function execute(current: WithdrawalOperationData, reasonValue: string) {
  const id = current.withdrawal.id;
  if (current.operation === 'retry') return retryWithdrawalTransfer(id);
  if (current.operation === 'succeeded')
    return confirmWithdrawalTransferSucceeded(id, reasonValue);
  if (current.operation === 'failed')
    return confirmWithdrawalTransferFailed(id, reasonValue);
  if (current.operation === 'acknowledged')
    return confirmWithdrawalTransferAcknowledged(id, reasonValue);
  if (current.operation === 'reject')
    return rejectWithdrawal(id, reasonValue || null);
  if (current.operation === 'terminate')
    return terminateWithdrawalTransfer(id, reasonValue);
  return updateWithdrawalRemark(id, reasonValue || null);
}

async function queryProviderOrder() {
  const transactionNo = data.value?.withdrawal.transactionNo;
  if (!transactionNo || querying.value) return;
  querying.value = true;
  try {
    queryResult.value = await queryAdminWithdrawalTransferOrder(transactionNo);
  } finally {
    querying.value = false;
  }
}
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <ElDescriptions v-if="data" :column="1" border>
      <ElDescriptionsItem label="ID">
        {{ data.withdrawal.id }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.amount')">
        {{ data.withdrawal.amount }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.transactionNo')">
        {{ data.withdrawal.transactionNo || '-' }}
      </ElDescriptionsItem>
    </ElDescriptions>

    <ElAlert
      v-if="impact"
      :title="impact"
      class="finance-record-alert withdrawal-operation__alert"
      show-icon
      type="warning"
    />

    <template v-if="canQueryTransfer">
      <ElButton
        :disabled="!data?.withdrawal.transactionNo"
        :loading="querying"
        @click="queryProviderOrder"
      >
        {{ $t('page.finance.withdrawal.queryTransferOrder') }}
      </ElButton>
      <ElDescriptions
        v-if="queryResult"
        class="withdrawal-operation__query-result"
        :column="1"
        border
      >
        <ElDescriptionsItem :label="$t('page.finance.fields.status')">
          {{ $t(transferOrderStatusMessageKeys[queryResult.status]) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.providerTransactionNo')"
        >
          {{ queryResult.providerTransactionNo }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.amount')">
          {{ queryResult.transferAmount }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.queriedAt')">
          {{ queryResult.queriedAt }}
        </ElDescriptionsItem>
      </ElDescriptions>
    </template>

    <ElInput
      v-if="operation !== 'retry'"
      v-model="reason"
      class="withdrawal-operation__reason"
      :placeholder="reasonPlaceholder"
      type="textarea"
      @input="validationError = ''"
    />
    <ElAlert
      v-if="validationError"
      :title="validationError"
      class="finance-record-alert withdrawal-operation__alert"
      show-icon
      type="error"
    />
  </Drawer>
</template>

<style scoped>
.withdrawal-operation__query-result,
.withdrawal-operation__reason {
  margin-top: 1rem;
}

.withdrawal-operation__alert {
  margin-top: 1rem;
}
</style>
