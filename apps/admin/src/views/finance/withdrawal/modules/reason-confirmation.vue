<script setup lang="ts">
import type { ReasonConfirmationData } from '../drawer-contracts';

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

const emit = defineEmits<{ success: [] }>();
const context = ref<ReasonConfirmationData>();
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
    if (!normalizedInput || [...normalizedInput].length > 500) {
      validationError.value = $t(
        'page.finance.withdrawal.reasonRequiredInvalid',
      );
      return;
    }
    validationError.value = '';
    drawerApi.lock();
    try {
      await current.submit(normalizedInput);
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
    context.value = drawerApi.getData<ReasonConfirmationData>();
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
      class="finance-record-alert withdrawal-reason-confirmation__alert"
      show-icon
      type="warning"
    />
    <ElInput
      v-model="input"
      class="withdrawal-reason-confirmation__input"
      :placeholder="context?.reasonLabel"
      :aria-label="context?.reasonLabel"
      type="textarea"
      @input="validationError = ''"
    />
    <ElAlert
      v-if="validationError"
      :title="validationError"
      class="finance-record-alert withdrawal-reason-confirmation__alert"
      show-icon
      type="error"
    />
  </Drawer>
</template>

<style scoped>
.withdrawal-reason-confirmation__alert,
.withdrawal-reason-confirmation__input {
  margin-top: 1rem;
}
</style>
