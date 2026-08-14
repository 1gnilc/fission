<script setup lang="ts">
import type { FinanceApi } from '#/api';

import { reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDatePicker,
  ElForm,
  ElFormItem,
  ElInput,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import { getAdminLedgerPage } from '#/api';
import { $t } from '#/locales';

const ledgerTypes = [
  'DEPOSIT',
  'DEPOSIT_GIFT',
  'WITHDRAWAL_HOLD',
  'WITHDRAWAL_RELEASE',
  'PENALTY',
  'REGISTRATION_GIFT',
  'WORK_EARNING',
  'REFERRAL_LEVEL_REWARD',
  'REFERRAL_TIER_REWARD',
] as const;
const ledgerDirections = ['INCOME', 'EXPENSE'] as const;
const entries = ref<FinanceApi.LedgerEntry[]>([]);
const loading = ref(false);
const loadFailed = ref(false);
const currentPage = ref(1);
const pageSize = ref(20);
const total = ref(0);
const createdRange = ref<[] | [Date, Date]>([]);
const filters = reactive({
  amountMax: '',
  amountMin: '',
  dialCode: '',
  direction: '' as '' | FinanceApi.LedgerDirection,
  phone: '',
  ref: '',
  type: '' as '' | FinanceApi.LedgerType,
});

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const result = await getAdminLedgerPage({
      amountMax: optional(filters.amountMax),
      amountMin: optional(filters.amountMin),
      createdFrom: createdRange.value[0]?.toISOString(),
      createdTo: createdRange.value[1]?.toISOString(),
      currentPage: currentPage.value,
      dialCode: optional(filters.dialCode),
      direction: filters.direction || undefined,
      pageSize: pageSize.value,
      phone: optional(filters.phone),
      ref: optional(filters.ref),
      type: filters.type || undefined,
    });
    entries.value = result.list;
    total.value = result.totalCount;
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function search() {
  currentPage.value = 1;
  void load();
}

function reset() {
  Object.assign(filters, {
    amountMax: '',
    amountMin: '',
    dialCode: '',
    direction: '',
    phone: '',
    ref: '',
    type: '',
  });
  createdRange.value = [];
  search();
}

function optional(value: string) {
  return value.trim() || undefined;
}

void load();
</script>

<template>
  <Page>
    <section class="finance-records">
      <header class="finance-records__header">
        <h1>{{ $t('page.finance.ledger.title') }}</h1>
      </header>
      <ElForm class="finance-records__filters" :model="filters" inline>
        <ElFormItem :label="$t('page.finance.fields.dialCode')">
          <ElInput v-model="filters.dialCode" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.phone')">
          <ElInput v-model="filters.phone" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.direction')">
          <ElSelect v-model="filters.direction" clearable>
            <ElOption
              v-for="direction in ledgerDirections"
              :key="direction"
              :label="$t(`page.finance.ledgerDirections.${direction}`)"
              :value="direction"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.type')">
          <ElSelect v-model="filters.type" clearable filterable>
            <ElOption
              v-for="type in ledgerTypes"
              :key="type"
              :label="$t(`page.finance.ledgerTypes.${type}`)"
              :value="type"
            />
          </ElSelect>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.reference')">
          <ElInput v-model="filters.ref" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.minimum')">
          <ElInput v-model="filters.amountMin" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.maximum')">
          <ElInput v-model="filters.amountMax" clearable />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.created')">
          <ElDatePicker
            v-model="createdRange"
            :end-placeholder="$t('page.finance.fields.rangeEnd')"
            :start-placeholder="$t('page.finance.fields.rangeStart')"
            type="datetimerange"
          />
        </ElFormItem>
        <ElFormItem>
          <ElButton type="primary" @click="search">
            {{ $t('page.rbacCommon.search') }}
          </ElButton>
          <ElButton @click="reset">{{ $t('page.rbacCommon.reset') }}</ElButton>
        </ElFormItem>
      </ElForm>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
      </ElAlert>
      <template v-else>
        <ElTable
          v-loading="loading"
          :data="entries"
          :empty-text="$t('page.finance.common.empty')"
          row-key="id"
        >
          <ElTableColumn prop="id" label="ID" width="90" />
          <ElTableColumn
            :label="$t('page.finance.fields.customer')"
            min-width="170"
          >
            <template #default="{ row }">
              +{{ row.dialCode }} {{ row.phone }} · {{ row.nickname }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            :label="$t('page.finance.fields.type')"
            min-width="200"
          >
            <template #default="{ row }">
              {{ $t(`page.finance.ledgerTypes.${row.type}`) }}
            </template>
          </ElTableColumn>
          <ElTableColumn
            :label="$t('page.finance.fields.direction')"
            width="110"
          >
            <template #default="{ row }">
              <ElTag :type="row.direction === 'INCOME' ? 'success' : 'danger'">
                {{ $t(`page.finance.ledgerDirections.${row.direction}`) }}
              </ElTag>
            </template>
          </ElTableColumn>
          <ElTableColumn
            prop="amount"
            :label="$t('page.finance.fields.amount')"
          />
          <ElTableColumn
            prop="balanceBefore"
            :label="$t('page.finance.fields.balanceBefore')"
          />
          <ElTableColumn
            prop="balanceAfter"
            :label="$t('page.finance.fields.balanceAfter')"
          />
          <ElTableColumn
            prop="ref"
            :label="$t('page.finance.fields.reference')"
            min-width="190"
          />
          <ElTableColumn
            prop="remark"
            :label="$t('page.finance.fields.remark')"
            min-width="180"
          />
          <ElTableColumn :label="$t('page.finance.fields.created')" width="180">
            <template #default="{ row }">
              {{ formatDateTime(row.createTime) }}
            </template>
          </ElTableColumn>
        </ElTable>
        <ElPagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          class="finance-records__pagination"
          layout="total, sizes, prev, pager, next"
          :total="total"
          @change="load"
        />
      </template>
    </section>
  </Page>
</template>

<style scoped>
.finance-records {
  display: grid;
  gap: 1rem;
  padding: 1.5rem;
}

.finance-records__header h1 {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.finance-records__filters {
  padding: 1rem;
  background: var(--el-fill-color-lighter);
  border-radius: 0.5rem;
}

.finance-records__pagination {
  justify-content: flex-end;
}
</style>
