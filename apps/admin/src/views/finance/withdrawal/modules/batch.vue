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
import { $t } from '#/locales';

import { withdrawalStatusMessageKeys } from '../../message-keys';

interface BatchData {
  operation: WithdrawalBatchOperation;
  withdrawals: FinanceApi.Withdrawal[];
}

interface BatchItem {
  channels: FinanceApi.TransferChannelOption[];
  paymentChannelId: string;
  preparationError?: string;
  withdrawal: FinanceApi.Withdrawal;
}

interface BatchResult {
  id: string;
  message: string;
  status?: FinanceApi.WithdrawalStatus;
  success: boolean;
}

const emit = defineEmits<{ complete: [] }>();

const operation = ref<WithdrawalBatchOperation>('approve');
const items = ref<BatchItem[]>([]);
const results = ref<BatchResult[]>([]);
const reason = ref('');
const validationError = ref('');
const preparing = ref(false);
const processing = ref(false);
let loadSequence = 0;

const hasUnavailableChannel = computed(
  () =>
    operation.value === 'transfer' &&
    items.value.some((item) => !item.paymentChannelId),
);
const confirmDisabled = computed(
  () =>
    preparing.value ||
    processing.value ||
    items.value.length === 0 ||
    hasUnavailableChannel.value,
);
const confirmText = computed(() => {
  const count = items.value.length;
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
      return;
    }
    const sequence = ++loadSequence;
    const data = drawerApi.getData<BatchData>();
    operation.value = data.operation;
    reason.value = '';
    validationError.value = '';
    results.value = [];
    items.value = data.withdrawals.map((withdrawal) => ({
      channels: [],
      paymentChannelId: '',
      withdrawal,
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
            const channels = await getWithdrawalTransferChannels(
              item.withdrawal.id,
              false,
            );
            return {
              ...item,
              channels,
              paymentChannelId: channels[0]?.id ?? '',
              preparationError:
                channels.length === 0
                  ? $t('page.finance.withdrawal.batch.noChannel')
                  : undefined,
            };
          } catch {
            return {
              ...item,
              preparationError: $t(
                'page.finance.withdrawal.batch.channelLoadFailed',
              ),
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

function failureMessage(error: unknown) {
  return error instanceof Error && error.message
    ? error.message
    : $t('page.finance.withdrawal.batch.failed');
}

async function readCurrentStatus(withdrawalId: string) {
  try {
    const current = await getAdminWithdrawalDetail(withdrawalId, false);
    return current.status;
  } catch {
    return undefined;
  }
}

async function confirmBatch() {
  if (confirmDisabled.value || results.value.length > 0) return;
  if (operation.value === 'reject' && !validateReason()) return;

  processing.value = true;
  results.value = [];
  drawerApi.lock();
  try {
    for (const item of items.value) {
      try {
        if (operation.value === 'approve') {
          await approveWithdrawal(item.withdrawal.id, false);
        } else if (operation.value === 'reject') {
          await rejectWithdrawal(
            item.withdrawal.id,
            reason.value || null,
            false,
          );
        } else {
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
          success: true,
        });
      } catch (error) {
        results.value.push({
          id: item.withdrawal.id,
          message: failureMessage(error),
          status: await readCurrentStatus(item.withdrawal.id),
          success: false,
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
    <ElAlert
      v-if="hasUnavailableChannel"
      :title="$t('page.finance.withdrawal.batch.channelRequired')"
      class="withdrawal-batch__alert"
      show-icon
      type="error"
    />

    <div class="withdrawal-batch__items" :aria-busy="preparing">
      <article
        v-for="item in items"
        :key="item.withdrawal.id"
        class="withdrawal-batch__item"
      >
        <div class="withdrawal-batch__identity">
          <strong>ID {{ item.withdrawal.id }}</strong>
          <span>
            +{{ item.withdrawal.dialCode }} {{ item.withdrawal.phone }}
          </span>
          <ElTag size="small">
            {{ $t(withdrawalStatusMessageKeys[item.withdrawal.status]) }}
          </ElTag>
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
        <template v-if="operation === 'transfer'">
          <ElSelect
            v-model="item.paymentChannelId"
            :disabled="preparing || processing || item.channels.length === 0"
            :placeholder="$t('page.finance.withdrawal.selectChannel')"
          >
            <ElOption
              v-for="channel in item.channels"
              :key="channel.id"
              :label="`${channel.title} (${channel.provider}${channel.providerChannelCode ? ` / ${channel.providerChannelCode}` : ''})`"
              :value="channel.id"
            />
          </ElSelect>
          <span v-if="item.preparationError" class="withdrawal-batch__error">
            {{ item.preparationError }}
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

    <ul v-if="results.length > 0" class="withdrawal-batch__results">
      <li v-for="result in results" :key="result.id">
        <ElTag :type="result.success ? 'success' : 'danger'">
          ID {{ result.id }}
        </ElTag>
        <ElTag v-if="result.status" type="info">
          {{ $t(withdrawalStatusMessageKeys[result.status]) }}
        </ElTag>
        <span v-else class="withdrawal-batch__error">
          {{ $t('page.finance.withdrawal.batch.currentStateUnavailable') }}
        </span>
        <span>{{ result.message }}</span>
      </li>
    </ul>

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
.withdrawal-batch__alert,
.withdrawal-batch__reason-label,
.withdrawal-batch__results {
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

.withdrawal-batch__results {
  display: grid;
  gap: 0.75rem;
  padding: 0;
  list-style: none;
}

.withdrawal-batch__results li {
  display: flex;
  gap: 0.75rem;
  align-items: center;
}
</style>
