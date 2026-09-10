<script setup lang="ts">
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElInput,
  ElMessage,
} from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { completeAdminDeposit, queryAdminDepositOrder } from '#/api';
import { $t } from '#/locales';

import { collectionOrderStatusMessageKeys } from '../../message-keys';

const emit = defineEmits<{ success: [] }>();

const deposit = ref<FinanceApi.Deposit>();
const amount = ref('');
const reason = ref('');
const queryResult = ref<FinanceApi.CollectionOrderQueryResult>();
const querying = ref(false);
const saved = ref(false);
const validationError = ref('');

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  confirmText: $t('page.finance.deposit.complete'),
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDiscardChanges(
      Boolean(reason.value.trim()) || amount.value !== deposit.value?.principal,
    );
  },
  async onConfirm() {
    const current = deposit.value;
    const completionAmount = amount.value;
    const completionReason = reason.value.trim();
    if (!current) return;
    if (!completionReason || [...completionReason].length > 500) {
      validationError.value = $t('page.finance.deposit.completeReasonInvalid');
      return;
    }
    if (!isPositiveAmount(completionAmount)) {
      validationError.value = $t('page.finance.deposit.completeAmountInvalid');
      return;
    }

    drawerApi.lock();
    try {
      await completeAdminDeposit(
        current.transactionNo,
        completionAmount,
        completionReason,
      );
      saved.value = true;
      ElMessage.success($t('page.finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  onOpenChange(open) {
    if (!open) {
      deposit.value = undefined;
      return;
    }
    deposit.value = drawerApi.getData<FinanceApi.Deposit>();
    amount.value = deposit.value.principal;
    reason.value = '';
    validationError.value = '';
    queryResult.value = undefined;
    saved.value = false;
    drawerApi.setState({ title: $t('page.finance.deposit.complete') });
  },
});

async function queryProviderOrder() {
  const current = deposit.value;
  if (!current || querying.value) return;
  querying.value = true;
  try {
    queryResult.value = await queryAdminDepositOrder(current.transactionNo);
    if (queryResult.value.paidAmount)
      amount.value = queryResult.value.paidAmount;
  } finally {
    querying.value = false;
  }
}

function isPositiveAmount(value: string) {
  if (!/^(?:0|[1-9][0-9]{0,16})(?:\.[0-9]{1,6})?$/u.test(value)) {
    return false;
  }
  return !/^0(?:\.0+)?$/u.test(value);
}
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <ElDescriptions v-if="deposit" :column="1" border>
      <ElDescriptionsItem :label="$t('page.finance.fields.transactionNo')">
        {{ deposit.transactionNo }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.principal')">
        {{ deposit.principal }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.customer')">
        +{{ deposit.dialCode }} {{ deposit.phone }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.deposit.queryOrder')">
        <ElButton
          :loading="querying"
          text
          type="primary"
          @click="queryProviderOrder"
        >
          {{ $t('page.rbacCommon.search') }}
        </ElButton>
      </ElDescriptionsItem>
      <ElDescriptionsItem
        v-if="queryResult"
        :label="$t('page.finance.fields.status')"
      >
        {{ $t(collectionOrderStatusMessageKeys[queryResult.status]) }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        v-if="queryResult"
        :label="$t('page.finance.fields.providerTransactionNo')"
      >
        {{ queryResult.providerTransactionNo }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        v-if="queryResult"
        :label="$t('page.finance.fields.originalAmount')"
      >
        {{ queryResult.originalAmount }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        v-if="queryResult"
        :label="$t('page.finance.fields.paidAmount')"
      >
        {{ queryResult.paidAmount }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        v-if="queryResult"
        :label="$t('page.finance.fields.queriedAt')"
      >
        {{ queryResult.queriedAt }}
      </ElDescriptionsItem>
    </ElDescriptions>

    <ElInput
      v-model="amount"
      class="deposit-completion__amount"
      :placeholder="$t('page.finance.deposit.completeAmount')"
      @input="validationError = ''"
    />
    <ElInput
      v-model="reason"
      class="deposit-completion__reason"
      :placeholder="$t('page.finance.deposit.completeReason')"
      type="textarea"
      @input="validationError = ''"
    />
    <ElAlert
      v-if="validationError"
      :title="validationError"
      class="deposit-completion__validation finance-record-alert"
      show-icon
      type="error"
    />
  </Drawer>
</template>

<style scoped>
.deposit-completion__amount,
.deposit-completion__reason {
  margin-top: 1rem;
}

.deposit-completion__validation {
  margin-top: 1rem;
}
</style>
