<script setup lang="ts">
import type { TransferInitiationData } from '../drawer-contracts';

import type { WithdrawalApi } from '#/api/finance';

import { onBeforeUnmount, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElMessage,
  ElOption,
  ElSelect,
} from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import {
  getWithdrawalTransferChannels,
  initiateWithdrawalTransfer,
} from '#/api/finance';
import { $t } from '#/locales';

const emit = defineEmits<{ refresh: []; success: [] }>();

const withdrawal = ref<TransferInitiationData>();
const channels = ref<WithdrawalApi.TransferChannelOption[]>([]);
const selectedPaymentChannelId = ref('');
const loading = ref(false);
const saved = ref(false);
const forceClose = ref(false);
let loadSequence = 0;
onBeforeUnmount(() => {
  loadSequence++;
});

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  confirmText: $t('page.finance.withdrawal.initiateTransfer'),
  async onBeforeClose() {
    if (saved.value || forceClose.value) return true;
    return confirmDiscardChanges(Boolean(selectedPaymentChannelId.value));
  },
  async onConfirm() {
    const current = withdrawal.value;
    const paymentChannelId = selectedPaymentChannelId.value;
    if (!current || loading.value || !paymentChannelId) return;
    drawerApi.lock();
    try {
      await initiateWithdrawalTransfer(current.id, paymentChannelId);
      saved.value = true;
      ElMessage.success($t('page.finance.withdrawal.transferAccepted'));
      emit('success');
      await drawerApi.close();
    } catch (error) {
      // 发起响应丢失时本地状态可能已变化，关闭 Drawer 并刷新权威状态。
      forceClose.value = true;
      await drawerApi.close();
      emit('refresh');
      throw error;
    } finally {
      forceClose.value = false;
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) {
      loadSequence++;
      withdrawal.value = undefined;
      return;
    }
    const sequence = ++loadSequence;
    withdrawal.value = drawerApi.getData<TransferInitiationData>();
    channels.value = [];
    selectedPaymentChannelId.value = '';
    saved.value = false;
    drawerApi.setState({ title: $t('page.finance.withdrawal.selectChannel') });
    loading.value = true;
    try {
      const result = await getWithdrawalTransferChannels(withdrawal.value.id);
      if (sequence === loadSequence) channels.value = result;
    } finally {
      if (sequence === loadSequence) loading.value = false;
    }
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-xl">
    <ElDescriptions v-if="withdrawal" :column="1" border>
      <ElDescriptionsItem label="ID">
        {{ withdrawal.id }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.amount')">
        {{ withdrawal.amount }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('page.finance.fields.bankAccount')">
        {{ withdrawal.bankName }} · {{ withdrawal.accountNumber }} ·
        {{ withdrawal.accountHolder }}
      </ElDescriptionsItem>
    </ElDescriptions>
    <ElAlert
      :title="$t('page.finance.withdrawal.initiateTransferImpact')"
      class="finance-record-alert withdrawal-transfer-initiation__warning"
      show-icon
      type="warning"
    />
    <ElSelect
      v-model="selectedPaymentChannelId"
      class="w-full"
      :disabled="loading"
      :loading="loading"
      :placeholder="$t('page.finance.withdrawal.selectChannel')"
    >
      <ElOption
        v-for="channel in channels"
        :key="channel.id"
        :label="`${channel.title} (${channel.provider}${channel.providerChannelCode ? ` / ${channel.providerChannelCode}` : ''})`"
        :value="channel.id"
      />
    </ElSelect>
  </Drawer>
</template>

<style scoped>
.withdrawal-transfer-initiation__warning {
  margin-bottom: 1rem;
}
</style>
