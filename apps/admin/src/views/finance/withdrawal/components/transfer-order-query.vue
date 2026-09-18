<script setup lang="ts">
import type { WithdrawalApi } from '#/api/finance';

import { onBeforeUnmount, ref, watch } from 'vue';

import { ElButton, ElDescriptions, ElDescriptionsItem } from 'element-plus';

import { queryAdminWithdrawalTransferOrder } from '#/api/finance';
import { $t } from '#/locales';

import { transferOrderStatusMessageKeys } from '../../message-keys';

/** 指定已观察转账尝试的只读查单输入。 */
const props = defineProps<{
  /** 目标转账尝试的交易编号；尚未有尝试时为 null，不能发起查询。 */
  transactionNo: null | string;
}>();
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

/** 只读取指定尝试的 Provider 证据，不自动确认结果；目标变化后旧结果和旧 loading 回写均失效。 */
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
    {{ $t('finance.withdrawal.queryTransferOrder') }}
  </ElButton>
  <ElDescriptions
    v-if="queryResult"
    class="transfer-order-query__result"
    :column="1"
    border
  >
    <ElDescriptionsItem :label="$t('finance.fields.status')">
      {{ $t(transferOrderStatusMessageKeys[queryResult.status]) }}
    </ElDescriptionsItem>
    <ElDescriptionsItem :label="$t('finance.fields.providerTransactionNo')">
      {{ queryResult.providerTransactionNo }}
    </ElDescriptionsItem>
    <ElDescriptionsItem :label="$t('finance.fields.amount')">
      {{ queryResult.transferAmount }}
    </ElDescriptionsItem>
    <ElDescriptionsItem :label="$t('finance.fields.queriedAt')">
      {{ queryResult.queriedAt }}
    </ElDescriptionsItem>
  </ElDescriptions>
</template>

<style scoped>
.transfer-order-query__result {
  margin-top: 1rem;
}
</style>
