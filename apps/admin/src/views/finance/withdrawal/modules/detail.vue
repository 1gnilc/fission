<script setup lang="ts">
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import { ElAlert, ElButton } from 'element-plus';

import { getAdminWithdrawalDetail, getPaymentTransactionData } from '#/api';
import { $t } from '#/locales';

const withdrawalId = ref('');
const detail = ref<FinanceApi.Withdrawal>();
const loading = ref(false);
const failed = ref(false);
const transactionData = ref<FinanceApi.PaymentTransactionData>();
const transactionDataLoading = ref(false);

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(open) {
    if (!open) {
      detail.value = undefined;
      return;
    }
    withdrawalId.value = drawerApi.getData<FinanceApi.Withdrawal>().id;
    transactionData.value = undefined;
    drawerApi.setState({ title: $t('page.finance.withdrawal.detailTitle') });
    await loadDetail();
  },
});

async function loadDetail() {
  if (!withdrawalId.value) return;
  loading.value = true;
  failed.value = false;
  detail.value = undefined;
  try {
    detail.value = await getAdminWithdrawalDetail(withdrawalId.value);
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}

function currentTransferAttemptId() {
  const transactionNo = detail.value?.transactionNo;
  if (!transactionNo) return undefined;
  return detail.value?.transferAttempts?.find(
    (attempt) => attempt.transactionNo === transactionNo,
  )?.id;
}

async function loadTransactionData() {
  const id = currentTransferAttemptId();
  if (!id || transactionDataLoading.value) return;
  transactionDataLoading.value = true;
  try {
    const result = await getPaymentTransactionData(id);
    // 详情刷新或切换记录后，不回填旧 Attempt 的迟到响应。
    if (currentTransferAttemptId() === id) transactionData.value = result;
  } finally {
    transactionDataLoading.value = false;
  }
}
</script>

<template>
  <Drawer class="w-full sm:max-w-3xl">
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
          <dd>{{ $t(`page.finance.withdrawalStatuses.${detail.status}`) }}</dd>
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
        <div>
          <dt>{{ $t('page.finance.paymentTransaction.requestData') }}</dt>
          <dd>
            <ElButton
              v-if="currentTransferAttemptId() && !transactionData"
              v-access:code="'finance:payment-transaction:data'"
              :loading="transactionDataLoading"
              text
              type="primary"
              @click="loadTransactionData"
            >
              {{ $t('page.finance.paymentTransaction.clickToLoad') }}
            </ElButton>
            <pre v-else-if="transactionData" class="withdrawal-detail__data">{{
              transactionData.requestData ?? '-'
            }}</pre>
            <span v-else>-</span>
          </dd>
        </div>
        <div>
          <dt>{{ $t('page.finance.paymentTransaction.responseData') }}</dt>
          <dd>
            <ElButton
              v-if="currentTransferAttemptId() && !transactionData"
              v-access:code="'finance:payment-transaction:data'"
              :loading="transactionDataLoading"
              text
              type="primary"
              @click="loadTransactionData"
            >
              {{ $t('page.finance.paymentTransaction.clickToLoad') }}
            </ElButton>
            <pre v-else-if="transactionData" class="withdrawal-detail__data">{{
              transactionData.responseData ?? '-'
            }}</pre>
            <span v-else>-</span>
          </dd>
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
            {{
              $t(`page.finance.paymentTransactionStatuses.${attempt.status}`)
            }}
          </strong>
          <span>
            {{ attempt.channelTitle }} · {{ attempt.provider }} /
            {{ attempt.providerChannelCode || '-' }}
          </span>
          <span>{{ attempt.errorMsg || attempt.completionReason || '-' }}</span>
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
  gap: 0.35rem;
  padding: 0.75rem;
  border: 1px solid var(--el-border-color);
}

.withdrawal-detail__data {
  box-sizing: border-box;
  width: 100%;
  min-width: 0;
  max-width: 100%;
  max-height: 18rem;
  padding: 0.75rem;
  margin: 0;
  overflow: auto;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  background: var(--el-fill-color-light);
}
</style>
