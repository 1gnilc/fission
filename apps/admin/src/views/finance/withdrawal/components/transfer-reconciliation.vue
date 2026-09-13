<script setup lang="ts">
import type { TransferReconciliationData } from '../drawer-contracts';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElInput,
  ElMessage,
} from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { $t } from '#/locales';

import TransferOrderQuery from './transfer-order-query.vue';

const emit = defineEmits<{ success: [] }>();
const context = ref<TransferReconciliationData>();
const input = ref('');
const initialInput = ref('');
const validationError = ref('');
const saved = ref(false);

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDiscardChanges(input.value !== initialInput.value);
  },
  async onConfirm() {
    const current = context.value;
    if (!current) return;
    const normalizedInput = input.value.trim();
    if ([...normalizedInput].length > 500) {
      validationError.value = $t(
        'page.finance.withdrawal.optionalReasonInvalid',
      );
      return;
    }
    validationError.value = '';
    drawerApi.lock();
    try {
      await current.submit(normalizedInput || null);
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
      context.value = undefined;
      return;
    }
    context.value = drawerApi.getData<TransferReconciliationData>();
    input.value = '';
    initialInput.value = input.value;
    validationError.value = '';
    saved.value = false;
    const title = context.value.title;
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
      :title="context.impact"
      class="finance-record-alert withdrawal-transfer-reconciliation__alert"
      show-icon
      type="warning"
    />
    <TransferOrderQuery
      v-if="context"
      :transaction-no="context.withdrawal.transactionNo"
    />
    <ElInput
      v-model="input"
      class="withdrawal-transfer-reconciliation__input"
      :placeholder="$t('page.finance.withdrawal.reconciliationReason')"
      :aria-label="$t('page.finance.withdrawal.reconciliationReason')"
      type="textarea"
      @input="validationError = ''"
    />
    <ElAlert
      v-if="validationError"
      :title="validationError"
      class="finance-record-alert withdrawal-transfer-reconciliation__alert"
      show-icon
      type="error"
    />
  </Drawer>
</template>

<style scoped>
.withdrawal-transfer-reconciliation__alert,
.withdrawal-transfer-reconciliation__input {
  margin-top: 1rem;
}
</style>
