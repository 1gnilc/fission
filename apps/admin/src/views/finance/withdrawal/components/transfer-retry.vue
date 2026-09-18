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
  /** 重试沿用抽屉中固定的尝试，失败后先刷新权威状态再决定下一步。 */
  async onConfirm() {
    const current = context.value;
    if (!current) return;
    drawerApi.lock();
    try {
      await retryWithdrawalTransfer(
        current.withdrawal.id,
        current.withdrawal.transactionNo,
      );
      ElMessage.success($t('finance.messages.saved'));
      emit('success');
      await drawerApi.close();
    } catch (error) {
      // 响应失败不能证明 Server 尚未处理；关闭旧操作并刷新，原异常仍交给既有处理链。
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
    const title = $t('finance.withdrawal.retryTransfer');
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
      <ElDescriptionsItem :label="$t('finance.fields.amount')">
        {{ context.withdrawal.amount }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('finance.fields.transactionNo')">
        {{ context.withdrawal.transactionNo || '-' }}
      </ElDescriptionsItem>
    </ElDescriptions>
    <ElAlert
      v-if="context"
      :title="
        $t('finance.withdrawal.retryTransferImpact', {
          transactionNo: context.withdrawal.transactionNo ?? '-',
        })
      "
      class="withdrawal-transfer-retry__alert"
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
