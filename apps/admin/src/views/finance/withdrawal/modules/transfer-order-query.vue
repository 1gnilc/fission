<script setup lang="ts">
import type { WithdrawalApi } from '#/api/finance';

import { onBeforeUnmount, ref, watch } from 'vue';

import { ElButton, ElDescriptions, ElDescriptionsItem } from 'element-plus';

import { queryAdminWithdrawalTransferOrder } from '#/api/finance';
import { $t } from '#/locales';

import { transferOrderStatusMessageKeys } from '../../message-keys';

const props = defineProps<{ transactionNo: null | string }>();
const queryResult = ref<WithdrawalApi.TransferOrderQueryResult>();
const querying = ref(false);
let queryGeneration = 0;
watch(
  () => props.transactionNo,
  () => {
    queryGeneration++;
    queryResult.value = undefined;
    querying.value = false;
  },
);
onBeforeUnmount(() => {
  queryGeneration++;
});

async function queryProviderOrder() {
  const transactionNo = props.transactionNo;
  if (!transactionNo || querying.value) return;
  const generation = ++queryGeneration;
  querying.value = true;
  try {
    const result = await queryAdminWithdrawalTransferOrder(transactionNo);
    if (generation === queryGeneration) queryResult.value = result;
  } finally {
    if (generation === queryGeneration) querying.value = false;
  }
}
</script>

<template>
  <ElButton
    :disabled="!transactionNo"
    :loading="querying"
    @click="queryProviderOrder"
  >
    {{ $t('page.finance.withdrawal.queryTransferOrder') }}
  </ElButton>
  <ElDescriptions
    v-if="queryResult"
    class="transfer-order-query__result"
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

<style scoped>
.transfer-order-query__result {
  margin-top: 1rem;
}
</style>
