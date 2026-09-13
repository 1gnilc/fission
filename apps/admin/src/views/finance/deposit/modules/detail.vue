<script setup lang="ts">
import type { DepositApi } from '#/api/finance';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
} from 'element-plus';

import { getAdminDepositDetail } from '#/api/finance';
import { $t } from '#/locales';

import PaymentEvidence from '../../components/payment-evidence.vue';

const deposit = ref<DepositApi.Deposit>();
const detail = ref<DepositApi.DepositDetail>();
const detailLoading = ref(false);
const detailFailed = ref(false);

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(open) {
    if (!open) {
      deposit.value = undefined;
      detail.value = undefined;
      return;
    }
    deposit.value = drawerApi.getData<DepositApi.Deposit>();
    drawerApi.setState({ title: $t('page.finance.deposit.detailTitle') });
    await loadDetail();
  },
});

async function loadDetail() {
  const current = deposit.value;
  if (!current) return;
  detailLoading.value = true;
  detailFailed.value = false;
  detail.value = undefined;
  try {
    detail.value = await getAdminDepositDetail(current.transactionNo);
  } catch {
    detailFailed.value = true;
  } finally {
    detailLoading.value = false;
  }
}
</script>

<template>
  <Drawer class="w-full sm:max-w-7xl">
    <ElAlert
      v-if="detailFailed"
      :title="$t('page.finance.messages.loadFailed')"
      class="finance-record-alert"
      type="error"
    >
      <ElButton @click="loadDetail">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <template v-else>
      <ElDescriptions
        v-loading="detailLoading"
        :column="1"
        border
        class="deposit-detail__descriptions"
        label-width="10rem"
      >
        <ElDescriptionsItem
          :label="$t('page.finance.fields.transactionStatus')"
        >
          {{ detail?.transactionStatus }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.provider')">
          {{ detail?.provider }}
        </ElDescriptionsItem>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.providerChannelCode')"
        >
          {{ detail?.providerChannelCode || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.checkoutUrl')">
          {{ detail?.checkoutUrl || '-' }}
        </ElDescriptionsItem>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.collectionRedirectUrl')"
        >
          {{ detail?.collectionRedirectUrl }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.callbackUrl')">
          {{ detail?.callbackUrl }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.reason')">
          {{ detail?.completionReason || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <PaymentEvidence
        v-if="detail && deposit"
        :payment-transaction-id="detail.paymentTransactionId"
        :transaction-no="deposit.transactionNo"
        class="deposit-detail__evidence"
      />
    </template>
  </Drawer>
</template>

<style scoped>
.deposit-detail__evidence {
  margin-top: 1rem;
}

.deposit-detail__descriptions :deep(.el-descriptions__table) {
  table-layout: fixed;
}

.deposit-detail__descriptions :deep(.el-descriptions__content) {
  min-width: 0;
  overflow-wrap: anywhere;
  white-space: normal;
}
</style>
