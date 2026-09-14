<script setup lang="ts">
import type { TransferAcknowledgementData } from '../drawer-contracts';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElMessage,
} from 'element-plus';

import { confirmWithdrawalTransferAcknowledged } from '#/api/finance';
import { $t } from '#/locales';

import TransferOrderQuery from './transfer-order-query.vue';

const emit = defineEmits<{ success: [] }>();
const context = ref<TransferAcknowledgementData>();

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  async onConfirm() {
    const current = context.value;
    if (!current) return;
    drawerApi.lock();
    try {
      await confirmWithdrawalTransferAcknowledged(
        current.withdrawal.id,
        current.withdrawal.transactionNo ?? '',
      );
      ElMessage.success($t('page.finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  onOpenChange(open) {
    if (!open) {
      context.value = undefined;
      return;
    }
    context.value = drawerApi.getData<TransferAcknowledgementData>();
    const title = $t('page.finance.withdrawal.confirmTransferAcknowledged');
    drawerApi.setState({ confirmText: title, title });
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <ElDescriptions v-if="context" :column="1" border>
      <ElDescriptionsItem label="ID">
        {{ context.withdrawal.id }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.amount')">
        {{ context.withdrawal.amount }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.transactionNo')">
        {{ context.withdrawal.transactionNo || '-' }}
      </ElDescriptionsItem>
    </ElDescriptions>
    <ElAlert
      v-if="context"
      :title="$t('page.finance.withdrawal.confirmTransferAcknowledgedImpact')"
      class="finance-record-alert withdrawal-transfer-acknowledgement__alert"
      show-icon
      type="warning"
    />
    <TransferOrderQuery
      v-if="context"
      :transaction-no="context.withdrawal.transactionNo"
    />
  </Drawer>
</template>

<style scoped>
.withdrawal-transfer-acknowledgement__alert {
  margin-top: 1rem;
}
</style>
