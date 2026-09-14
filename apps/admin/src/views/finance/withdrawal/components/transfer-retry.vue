<script setup lang="ts">
import type { TransferRetryData } from '../drawer-contracts';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElMessage,
} from 'element-plus';

import { retryWithdrawalTransfer } from '#/api/finance';
import { $t } from '#/locales';

import TransferOrderQuery from './transfer-order-query.vue';

const emit = defineEmits<{ refresh: []; success: [] }>();
const context = ref<TransferRetryData>();

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  async onConfirm() {
    const current = context.value;
    if (!current) return;
    drawerApi.lock();
    try {
      await retryWithdrawalTransfer(
        current.withdrawal.id,
        current.withdrawal.transactionNo,
      );
      ElMessage.success($t('page.finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } catch (error) {
      // A failed response does not establish whether the server processed this retry.
      await drawerApi.close();
      emit('refresh');
      throw error;
    } finally {
      drawerApi.unlock();
    }
  },
  onOpenChange(open) {
    if (!open) {
      context.value = undefined;
      return;
    }
    context.value = drawerApi.getData<TransferRetryData>();
    const title = $t('page.finance.withdrawal.retryTransfer');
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
      :title="
        $t('page.finance.withdrawal.retryTransferImpact', {
          transactionNo: context.withdrawal.transactionNo ?? '-',
        })
      "
      class="finance-record-alert withdrawal-transfer-retry__alert"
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
.withdrawal-transfer-retry__alert {
  margin-top: 1rem;
}
</style>
