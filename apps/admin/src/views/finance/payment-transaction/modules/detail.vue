<script setup lang="ts">
import type { PaymentTransactionApi } from '#/api/finance';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { ElDescriptions, ElDescriptionsItem } from 'element-plus';

import { $t } from '#/locales';

import PaymentEvidence from '../../components/payment-evidence.vue';
import {
  paymentOperationMessageKeys,
  paymentTransactionStatusMessageKeys,
  paymentTransactionTypeMessageKeys,
} from '../../message-keys';

const transaction = ref<PaymentTransactionApi.PaymentTransaction>();

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  onOpenChange(open) {
    if (!open) {
      transaction.value = undefined;
      return;
    }
    transaction.value =
      drawerApi.getData<PaymentTransactionApi.PaymentTransaction>();
    drawerApi.setState({ title: $t('page.finance.paymentTransaction.detail') });
  },
});
</script>

<template>
  <Drawer class="w-full sm:max-w-5xl">
    <template v-if="transaction">
      <ElDescriptions :column="1" border label-width="10rem">
        <ElDescriptionsItem :label="$t('page.finance.fields.transactionNo')">
          {{ transaction.transactionNo }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.type')">
          {{ $t(paymentTransactionTypeMessageKeys[transaction.type]) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.reference')">
          {{ transaction.refId }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.paymentOperation')">
          {{ $t(paymentOperationMessageKeys[transaction.operation]) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem :label="$t('page.finance.fields.status')">
          {{ $t(paymentTransactionStatusMessageKeys[transaction.status]) }}
        </ElDescriptionsItem>
        <ElDescriptionsItem
          :label="$t('page.finance.fields.providerTransactionNo')"
        >
          {{ transaction.providerTransactionNo || '-' }}
        </ElDescriptionsItem>
      </ElDescriptions>

      <PaymentEvidence
        :payment-transaction-id="transaction.id"
        :transaction-no="transaction.transactionNo"
        class="payment-transaction-detail__evidence"
      />
    </template>
  </Drawer>
</template>

<style scoped>
.payment-transaction-detail__evidence {
  margin-top: 1rem;
}
</style>
