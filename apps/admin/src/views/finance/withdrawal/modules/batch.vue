<script setup lang="ts">
import type { WithdrawalBatchOperation } from '../batch';

import type { FinanceApi } from '#/api';

import { computed, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElInput,
  ElOption,
  ElSelect,
  ElTag,
} from 'element-plus';

import {
  approveWithdrawal,
  getAdminWithdrawalDetail,
  getWithdrawalTransferChannels,
  initiateWithdrawalTransfer,
  rejectWithdrawal,
} from '#/api';
import { getPublicRequestErrorMessage } from '#/api/error-message';
import { $t } from '#/locales';

import { withdrawalStatusMessageKeys } from '../../message-keys';

interface BatchData {
  operation: WithdrawalBatchOperation;
  withdrawals: FinanceApi.Withdrawal[];
}

type BatchItem = (
  | {
      channels: [
        FinanceApi.TransferChannelOption,
        ...FinanceApi.TransferChannelOption[],
      ];
      kind: 'ready';
      paymentChannelId: string;
    }
  | { kind: 'plain' }
  | { kind: 'query-failed' }
  | { kind: 'unavailable' }
) & {
  withdrawal: FinanceApi.Withdrawal;
};

type BatchOutcome = 'failed' | 'not-executed' | 'skipped' | 'succeeded';

interface BatchResult {
  id: string;
  message: string;
  outcome: BatchOutcome;
  status?: FinanceApi.WithdrawalStatus;
}

const emit = defineEmits<{ complete: [] }>();

const operation = ref<WithdrawalBatchOperation>('approve');
const items = ref<BatchItem[]>([]);
const results = ref<BatchResult[]>([]);
const rows = computed(() => {
  const byId = new Map(results.value.map((result) => [result.id, result]));
  return items.value.map((item) => ({
    item,
    result: byId.get(item.withdrawal.id),
  }));
});
const reason = ref('');
const validationError = ref('');
const preparing = ref(false);
const processing = ref(false);
let loadSequence = 0;

const readyCount = computed(
  () => items.value.filter((item) => item.kind === 'ready').length,
);
const skippedCount = computed(
  () => items.value.filter((item) => item.kind === 'unavailable').length,
);
const queryFailedCount = computed(
  () => items.value.filter((item) => item.kind === 'query-failed').length,
);
const noExecutableTransfer = computed(
  () =>
    operation.value === 'transfer' &&
    !preparing.value &&
    readyCount.value === 0,
);
const resultCounts = computed(() => ({
  failed: results.value.filter((result) => result.outcome === 'failed').length,
  notExecuted: results.value.filter(
    (result) => result.outcome === 'not-executed',
  ).length,
  skipped: results.value.filter((result) => result.outcome === 'skipped')
    .length,
  succeeded: results.value.filter((result) => result.outcome === 'succeeded')
    .length,
}));
const confirmDisabled = computed(
  () =>
    preparing.value ||
    processing.value ||
    items.value.length === 0 ||
    noExecutableTransfer.value,
);
const confirmText = computed(() => {
  const count =
    operation.value === 'transfer' ? readyCount.value : items.value.length;
  return $t(`page.finance.withdrawal.batch.confirm.${operation.value}`, {
    count,
  });
});

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  onBeforeClose: () => !processing.value,
  showConfirmButton: false,
  async onOpenChange(open) {
    if (!open) {
      loadSequence++;
      items.value = [];
      results.value = [];
      preparing.value = false;
      return;
    }
    const sequence = ++loadSequence;
    const data = drawerApi.getData<BatchData>();
    operation.value = data.operation;
    reason.value = '';
    validationError.value = '';
    results.value = [];
    items.value = data.withdrawals.map((withdrawal) => ({
      kind: 'plain',
      withdrawal: { ...withdrawal },
    }));
    drawerApi.setState({
      title: $t(`page.finance.withdrawal.batch.title.${data.operation}`),
    });
    if (data.operation !== 'transfer') return;

    preparing.value = true;
    try {
      const prepared = await Promise.all(
        items.value.map(async (item): Promise<BatchItem> => {
          try {
            const [firstChannel, ...remainingChannels] =
              await getWithdrawalTransferChannels(item.withdrawal.id, false);
            return firstChannel
              ? {
                  channels: [firstChannel, ...remainingChannels],
                  kind: 'ready',
                  paymentChannelId: firstChannel.id,
                  withdrawal: item.withdrawal,
                }
              : { kind: 'unavailable', withdrawal: item.withdrawal };
          } catch {
            return {
              kind: 'query-failed',
              withdrawal: item.withdrawal,
            };
          }
        }),
      );
      if (sequence === loadSequence) items.value = prepared;
    } finally {
      if (sequence === loadSequence) preparing.value = false;
    }
  },
});

function validateReason() {
  if (reason.value !== reason.value.trim() || [...reason.value].length > 500) {
    validationError.value = $t(
      'page.finance.withdrawal.batch.rejectionReasonInvalid',
    );
    return false;
  }
  validationError.value = '';
  return true;
}

async function readCurrentStatus(withdrawalId: string) {
  try {
    const current = await getAdminWithdrawalDetail(withdrawalId, false);
    return current.status;
  } catch {
    return undefined;
  }
}

function failureMessage(error: unknown) {
  return (
    getPublicRequestErrorMessage(error) ||
    (error instanceof Error && error.message
      ? error.message
      : $t('page.finance.withdrawal.batch.failed'))
  );
}

function resultLabel(result: BatchResult) {
  if (result.outcome === 'succeeded') return result.message;
  const messageKeys = {
    failed: 'page.finance.withdrawal.batch.resultFailed',
    'not-executed': 'page.finance.withdrawal.batch.notExecuted',
    skipped: 'page.finance.withdrawal.batch.skipped',
  };
  return $t(messageKeys[result.outcome]);
}

function resultType(outcome: BatchOutcome) {
  if (outcome === 'succeeded') return 'success';
  if (outcome === 'failed') return 'danger';
  if (outcome === 'skipped') return 'warning';
  return 'info';
}

async function confirmBatch() {
  if (confirmDisabled.value || results.value.length > 0) return;
  if (operation.value === 'reject' && !validateReason()) return;

  processing.value = true;
  results.value = [];
  drawerApi.lock();
  try {
    for (const item of items.value) {
      if (operation.value === 'transfer' && item.kind !== 'ready') {
        const skipped = item.kind === 'unavailable';
        results.value.push({
          id: item.withdrawal.id,
          message: $t(
            skipped
              ? 'page.finance.withdrawal.batch.noChannel'
              : 'page.finance.withdrawal.batch.channelLoadFailed',
          ),
          outcome: skipped ? 'skipped' : 'not-executed',
          status: await readCurrentStatus(item.withdrawal.id),
        });
        continue;
      }
      try {
        if (operation.value === 'approve') {
          await approveWithdrawal(item.withdrawal.id, false);
        } else if (operation.value === 'reject') {
          await rejectWithdrawal(
            item.withdrawal.id,
            reason.value || null,
            false,
          );
        } else if (item.kind === 'ready') {
          await initiateWithdrawalTransfer(
            item.withdrawal.id,
            item.paymentChannelId,
            false,
          );
        }
        results.value.push({
          id: item.withdrawal.id,
          message: $t(
            `page.finance.withdrawal.batch.succeeded.${operation.value}`,
          ),
          status: await readCurrentStatus(item.withdrawal.id),
          outcome: 'succeeded',
        });
      } catch (error) {
        results.value.push({
          id: item.withdrawal.id,
          message: failureMessage(error),
          status: await readCurrentStatus(item.withdrawal.id),
          outcome: 'failed',
        });
      }
    }
    emit('complete');
    drawerApi.setState({
      title: $t('page.finance.withdrawal.batch.resultTitle'),
    });
  } finally {
    processing.value = false;
    drawerApi.unlock();
  }
}

function close() {
  void drawerApi.close();
}
</script>

<template>
  <Drawer class="w-full sm:max-w-4xl">
    <div
      v-if="operation === 'transfer'"
      class="withdrawal-batch__summary"
      role="status"
      aria-live="polite"
    >
      <span>{{
        $t('page.finance.withdrawal.batch.selected', { count: items.length })
      }}</span>
      <span v-if="preparing">{{
        $t('page.finance.withdrawal.batch.preparing')
      }}</span>
      <template v-else-if="results.length === 0">
        <span>{{
          $t('page.finance.withdrawal.batch.ready', { count: readyCount })
        }}</span>
        <span>{{
          $t('page.finance.withdrawal.batch.willSkip', { count: skippedCount })
        }}</span>
        <span v-if="queryFailedCount">
          {{
            $t('page.finance.withdrawal.batch.queryFailedCount', {
              count: queryFailedCount,
            })
          }}
        </span>
      </template>
      <template v-else>
        <span>{{
          $t('page.finance.withdrawal.batch.succeededCount', {
            count: resultCounts.succeeded,
          })
        }}</span>
        <span>{{
          $t('page.finance.withdrawal.batch.failedCount', {
            count: resultCounts.failed,
          })
        }}</span>
        <span>{{
          $t('page.finance.withdrawal.batch.skippedCount', {
            count: resultCounts.skipped,
          })
        }}</span>
        <span v-if="resultCounts.notExecuted">
          {{
            $t('page.finance.withdrawal.batch.notExecutedCount', {
              count: resultCounts.notExecuted,
            })
          }}
        </span>
      </template>
    </div>
    <ElAlert
      v-if="noExecutableTransfer"
      :title="$t('page.finance.withdrawal.batch.noExecutableTransfer')"
      class="withdrawal-batch__alert"
      show-icon
      type="error"
    />

    <div class="withdrawal-batch__items" :aria-busy="preparing">
      <article
        v-for="{ item, result } in rows"
        :key="item.withdrawal.id"
        class="withdrawal-batch__item"
      >
        <div class="withdrawal-batch__identity">
          <strong>ID {{ item.withdrawal.id }}</strong>
          <span>
            +{{ item.withdrawal.dialCode }} {{ item.withdrawal.phone }}
          </span>
          <span class="withdrawal-batch__statuses">
            <ElTag size="small">
              {{ $t(withdrawalStatusMessageKeys[item.withdrawal.status]) }}
            </ElTag>
            <ElTag
              v-if="result"
              size="small"
              :title="
                result.status
                  ? $t(withdrawalStatusMessageKeys[result.status])
                  : undefined
              "
              :type="resultType(result.outcome)"
            >
              {{ resultLabel(result) }}
            </ElTag>
          </span>
        </div>
        <div class="withdrawal-batch__amounts">
          <span>
            {{ $t('page.finance.withdrawal.batch.amount') }}
            {{ item.withdrawal.amount }}
          </span>
          <span>
            {{ $t('page.finance.withdrawal.batch.fee') }}
            {{ item.withdrawal.fee }}
          </span>
          <span>
            {{ $t('page.finance.withdrawal.batch.transferAmount') }}
            {{ item.withdrawal.netAmount }}
          </span>
        </div>
        <div class="withdrawal-batch__recipient">
          {{ item.withdrawal.bankName }} · {{ item.withdrawal.accountNumber }} ·
          {{ item.withdrawal.accountHolder }}
        </div>
        <div
          v-if="
            result &&
            (!result.status ||
              result.outcome !== 'succeeded' ||
              operation === 'transfer')
          "
          class="withdrawal-batch__result"
          aria-live="polite"
        >
          <ElTag v-if="result.status" size="small" type="info">
            {{ $t(withdrawalStatusMessageKeys[result.status]) }}
          </ElTag>
          <span v-else class="withdrawal-batch__error">
            {{ $t('page.finance.withdrawal.batch.currentStateUnavailable') }}
          </span>
          <span
            v-if="result.outcome !== 'succeeded'"
            :class="
              result.outcome === 'failed'
                ? 'withdrawal-batch__error'
                : 'withdrawal-batch__notice'
            "
          >
            {{ result.message }}
          </span>
        </div>
        <template v-if="operation === 'transfer'">
          <ElSelect
            v-if="item.kind === 'ready'"
            v-model="item.paymentChannelId"
            :disabled="processing || results.length > 0"
            :placeholder="$t('page.finance.withdrawal.selectChannel')"
          >
            <ElOption
              v-for="channel in item.channels"
              :key="channel.id"
              :label="`${channel.title} (${channel.provider}${channel.providerChannelCode ? ` / ${channel.providerChannelCode}` : ''})`"
              :value="channel.id"
            />
          </ElSelect>
          <span
            v-else-if="item.kind === 'unavailable' && !result"
            class="withdrawal-batch__notice"
          >
            <ElTag size="small" type="warning">
              {{ $t('page.finance.withdrawal.batch.willSkipLabel') }}
            </ElTag>
            {{ $t('page.finance.withdrawal.batch.noChannel') }}
          </span>
          <span
            v-else-if="item.kind === 'query-failed' && !result"
            class="withdrawal-batch__notice"
          >
            <ElTag size="small" type="info">
              {{ $t('page.finance.withdrawal.batch.notExecuted') }}
            </ElTag>
            {{ $t('page.finance.withdrawal.batch.channelLoadFailed') }}
          </span>
        </template>
      </article>
    </div>

    <template v-if="operation === 'reject' && results.length === 0">
      <label class="withdrawal-batch__reason-label">
        {{ $t('page.finance.withdrawal.batch.rejectionReasonOptional') }}
      </label>
      <ElInput
        v-model="reason"
        :disabled="processing"
        maxlength="500"
        type="textarea"
        @input="validationError = ''"
      />
      <ElAlert
        v-if="validationError"
        :title="validationError"
        class="withdrawal-batch__alert"
        show-icon
        type="error"
      />
    </template>

    <template #footer>
      <ElButton
        v-if="results.length === 0 || processing"
        :disabled="processing"
        @click="close"
      >
        {{ $t('page.finance.withdrawal.batch.back') }}
      </ElButton>
      <ElButton
        v-if="results.length === 0 || processing"
        type="primary"
        :disabled="confirmDisabled"
        :loading="processing"
        @click="confirmBatch"
      >
        {{ confirmText }}
      </ElButton>
      <ElButton v-else type="primary" :disabled="processing" @click="close">
        {{ $t('page.finance.withdrawal.batch.close') }}
      </ElButton>
    </template>
  </Drawer>
</template>

<style scoped>
.withdrawal-batch__summary {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem 1.25rem;
  margin-bottom: 1rem;
  font-weight: 500;
}

.withdrawal-batch__notice {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
  color: var(--el-text-color-regular);
}

.withdrawal-batch__alert,
.withdrawal-batch__reason-label {
  margin-bottom: 1rem;
}

.withdrawal-batch__items {
  display: grid;
  gap: 1rem;
}

.withdrawal-batch__item {
  display: grid;
  gap: 0.75rem;
  padding: 1rem;
  border: 1px solid var(--el-border-color);
  border-radius: 0.5rem;
}

.withdrawal-batch__identity,
.withdrawal-batch__amounts {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem 1.25rem;
  align-items: center;
}

.withdrawal-batch__recipient {
  color: var(--el-text-color-secondary);
}

.withdrawal-batch__error {
  color: var(--el-color-danger);
}

.withdrawal-batch__reason-label {
  display: block;
  margin-top: 1rem;
  font-weight: 600;
}

.withdrawal-batch__statuses {
  display: inline-flex;
  gap: 0.5rem;
  align-items: center;
}

.withdrawal-batch__result {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
}
</style>
