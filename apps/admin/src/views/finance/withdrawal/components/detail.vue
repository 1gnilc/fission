<script setup lang="ts">
import type { WithdrawalDetailData } from '../drawer-contracts';

import type { WithdrawalApi } from '#/api/finance';

import { onBeforeUnmount, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { ElAlert, ElButton } from 'element-plus';

import { getAdminWithdrawalDetail } from '#/api/finance';
import { $t } from '#/locales';

import PaymentEvidence from '../../components/payment-evidence.vue';
import {
  paymentTransactionStatusMessageKeys,
  withdrawalStatusMessageKeys,
} from '../../message-keys';
import { formatTransferAttemptChannel } from '../../payment-channel-label';

const withdrawalId = ref('');
const detail = ref<WithdrawalApi.WithdrawalDetail>();
const loading = ref(false);
const failed = ref(false);
let loadGeneration = 0;
onBeforeUnmount(() => {
  loadGeneration++;
});

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(open) {
    if (!open) {
      loadGeneration++;
      withdrawalId.value = '';
      detail.value = undefined;
      return;
    }
    withdrawalId.value = drawerApi.getData<WithdrawalDetailData>().withdrawalId;
    drawerApi.setState({ title: $t('page.finance.withdrawal.detailTitle') });
    await loadDetail();
  },
});

async function loadDetail() {
  if (!withdrawalId.value) return;
  const generation = ++loadGeneration;
  const id = withdrawalId.value;
  loading.value = true;
  failed.value = false;
  detail.value = undefined;
  try {
    const result = await getAdminWithdrawalDetail(id);
    if (generation === loadGeneration) detail.value = result;
  } catch {
    if (generation === loadGeneration) failed.value = true;
  } finally {
    if (generation === loadGeneration) loading.value = false;
  }
}
</script>

<template>
  <Drawer class="w-full sm:max-w-7xl">
    <ElAlert
      v-if="failed"
      :title="$t('page.finance.messages.loadFailed')"
      class="finance-record-alert"
      type="error"
    >
      <ElButton @click="loadDetail">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <div v-else v-loading="loading" class="withdrawal-detail">
      <dl v-if="detail">
        <div>
          <dt>ID</dt>
          <dd>{{ detail.id }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.status') }}</dt>
          <dd>{{ $t(withdrawalStatusMessageKeys[detail.status]) }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.customer') }}</dt>
          <dd>+{{ detail.dialCode }} {{ detail.phone }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.bankAccount') }}</dt>
          <dd>
            {{ detail.bankName }} · {{ detail.accountNumber }} ·
            {{ detail.accountHolder }}
          </dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.provider') }}</dt>
          <dd>{{ detail.provider || '-' }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.providerChannelCode') }}</dt>
          <dd>{{ detail.providerChannelCode || '-' }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.amount') }}</dt>
          <dd>{{ detail.amount }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.fee') }}</dt>
          <dd>{{ detail.fee }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.fields.netAmount') }}</dt>
          <dd>{{ detail.netAmount }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.withdrawal.rejectionReason') }}</dt>
          <dd>{{ detail.rejectionReason || '-' }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.withdrawal.remark') }}</dt>
          <dd>{{ detail.remark || '-' }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.withdrawal.errorMsg') }}</dt>
          <dd>{{ detail.errorMsg || '-' }}</dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.withdrawal.terminationReason') }}</dt>
          <dd>{{ detail.terminationReason || '-' }}</dd>
        </div>
      </dl>

      <section
        v-if="detail?.transferAttempts?.length"
        class="withdrawal-detail__attempts"
      >
        <h3>{{ $t('page.finance.withdrawal.attemptHistory') }}</h3>
        <article
          v-for="attempt in detail.transferAttempts"
          :key="attempt.id"
          class="withdrawal-detail__attempt"
        >
          <strong>
            {{ attempt.transactionNo }} ·
            {{ $t(paymentTransactionStatusMessageKeys[attempt.status]) }}
          </strong>
          <span>
            {{ formatTransferAttemptChannel(attempt) }}
          </span>
          <span>{{ attempt.errorMsg || attempt.completionReason || '-' }}</span>
          <PaymentEvidence
            :payment-transaction-id="attempt.id"
            :transaction-no="attempt.transactionNo"
            class="withdrawal-detail__evidence"
          />
        </article>
      </section>
    </div>
  </Drawer>
</template>

<style scoped>
.withdrawal-detail dl {
  display: grid;
  gap: 0;
  margin: 0;
  border: 1px solid var(--el-border-color);
}

.withdrawal-detail dl div {
  display: grid;
  grid-template-columns: 12rem minmax(0, 1fr);
  border-bottom: 1px solid var(--el-border-color);
}

.withdrawal-detail dt,
.withdrawal-detail dd {
  padding: 0.75rem;
  margin: 0;
  overflow-wrap: anywhere;
}

.withdrawal-detail dt {
  background: var(--el-fill-color-light);
}

.withdrawal-detail dd {
  min-width: 0;
}

.withdrawal-detail__attempts {
  display: grid;
  gap: 0.75rem;
  margin-top: 1rem;
}

.withdrawal-detail__attempt {
  display: grid;
  gap: 0.75rem;
  min-width: 0;
  padding: 0.75rem;
  overflow-wrap: anywhere;
  border: 1px solid var(--el-border-color);
}

.withdrawal-detail__evidence {
  margin-top: 0.25rem;
}
</style>
