<script setup lang="ts">
import type { RemarkData } from '../drawer-contracts';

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
import { updateWithdrawalRemark } from '#/api/finance';
import { $t } from '#/locales';

const emit = defineEmits<{ success: [] }>();
const context = ref<RemarkData>();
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
      validationError.value = $t('page.finance.withdrawal.remarkInvalid');
      return;
    }
    validationError.value = '';
    drawerApi.lock();
    try {
      await updateWithdrawalRemark(
        current.withdrawal.id,
        normalizedInput || null,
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
      context.value = undefined;
      return;
    }
    context.value = drawerApi.getData<RemarkData>();
    input.value = context.value.withdrawal.remark ?? '';
    initialInput.value = input.value;
    validationError.value = '';
    saved.value = false;
    const title = $t('page.finance.withdrawal.editRemark');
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
    <ElInput
      v-model="input"
      class="withdrawal-remark__input"
      :placeholder="$t('page.finance.withdrawal.remark')"
      :aria-label="$t('page.finance.withdrawal.remark')"
      type="textarea"
      @input="validationError = ''"
    />
    <ElAlert
      v-if="validationError"
      :title="validationError"
      class="finance-record-alert withdrawal-remark__alert"
      show-icon
      type="error"
    />
  </Drawer>
</template>

<style scoped>
.withdrawal-remark__alert,
.withdrawal-remark__input {
  margin-top: 1rem;
}
</style>
