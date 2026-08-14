<script setup lang="ts">
import type { FormInstance, FormRules } from 'element-plus';

import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElSwitch,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import {
  createDepositAmountOption,
  createDepositChannel,
  createWithdrawalAmountOption,
  createWithdrawalBank,
  getDepositAmountOptions,
  getDepositChannel,
  getDepositChannels,
  getWithdrawalAmountOptions,
  getWithdrawalBanks,
  removeDepositAmountOption,
  removeDepositChannel,
  removeWithdrawalAmountOption,
  removeWithdrawalBank,
  updateDepositAmountOption,
  updateDepositChannel,
  updateWithdrawalAmountOption,
  updateWithdrawalBank,
} from '#/api';
import { $t } from '#/locales';

type CatalogKind =
  | 'deposit-amount'
  | 'deposit-channel'
  | 'withdrawal-amount'
  | 'withdrawal-bank';

interface CatalogForm {
  amount: string;
  code: string;
  gateway: string;
  gift: string;
  maxAmount: string;
  minAmount: string;
  name: string;
  secret: string;
  status: boolean;
  title: string;
}

interface CatalogRow extends CatalogForm {
  createTime?: string;
  id: string;
  updateTime?: string;
}

const props = defineProps<{ kind: CatalogKind }>();
const rows = ref<CatalogRow[]>([]);
const loading = ref(false);
const loadFailed = ref(false);
const dialogOpen = ref(false);
const saving = ref(false);
const editingId = ref('');
const initialForm = ref('');
const formRef = ref<FormInstance>();
const form = reactive<CatalogForm>(emptyForm());
const amountPattern = /^(?:0|[1-9]\d{0,16})\.\d{2}$/;

const titleKey = computed(
  () =>
    ({
      'deposit-amount': 'page.finance.depositAmount.title',
      'deposit-channel': 'page.finance.depositChannel.title',
      'withdrawal-amount': 'page.finance.withdrawalAmount.title',
      'withdrawal-bank': 'page.finance.withdrawalBank.title',
    })[props.kind],
);
const isAmount = computed(() => props.kind.endsWith('amount'));
const isChannel = computed(() => props.kind === 'deposit-channel');
const isBank = computed(() => props.kind === 'withdrawal-bank');
const createAccessCode = computed(() => `finance:${props.kind}:create`);
const updateAccessCode = computed(() => `finance:${props.kind}:update`);
const removeAccessCode = computed(() => `finance:${props.kind}:remove`);
const rules: FormRules<CatalogForm> = {
  amount: [
    {
      pattern: amountPattern,
      message: $t('page.finance.validation.decimal'),
      trigger: 'blur',
    },
  ],
  code: [{ required: true, trigger: 'blur' }],
  gateway: [{ required: true, trigger: 'blur' }],
  gift: [
    {
      pattern: amountPattern,
      message: $t('page.finance.validation.decimal'),
      trigger: 'blur',
    },
  ],
  maxAmount: [
    {
      pattern: amountPattern,
      message: $t('page.finance.validation.decimal'),
      trigger: 'blur',
    },
  ],
  minAmount: [
    {
      pattern: amountPattern,
      message: $t('page.finance.validation.decimal'),
      trigger: 'blur',
    },
  ],
  name: [{ required: true, trigger: 'blur' }],
  secret: [{ required: true, trigger: 'blur' }],
  title: [{ required: true, trigger: 'blur' }],
};

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    if (props.kind === 'deposit-channel') {
      const items = await getDepositChannels();
      rows.value = items.map((item) => ({
        ...emptyForm(),
        ...item,
      }));
    } else if (props.kind === 'deposit-amount') {
      const items = await getDepositAmountOptions();
      rows.value = items.map((item) => ({
        ...emptyForm(),
        ...item,
      }));
    } else if (props.kind === 'withdrawal-bank') {
      const items = await getWithdrawalBanks();
      rows.value = items.map((item) => ({
        ...emptyForm(),
        ...item,
      }));
    } else {
      const items = await getWithdrawalAmountOptions();
      rows.value = items.map((item) => ({
        ...emptyForm(),
        ...item,
      }));
    }
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  editingId.value = '';
  Object.assign(form, emptyForm());
  initialForm.value = serializeForm();
  dialogOpen.value = true;
}

async function openEdit(row: Record<string, unknown>) {
  const current = findRow(row);
  if (!current) return;
  editingId.value = current.id;
  const editable = isChannel.value
    ? await getDepositChannel(current.id)
    : current;
  Object.assign(form, emptyForm(), editable);
  initialForm.value = serializeForm();
  dialogOpen.value = true;
}

async function save() {
  if (!(await formRef.value?.validate())) return;
  saving.value = true;
  try {
    if (props.kind === 'deposit-channel') {
      const data = {
        code: normalizeOpaque(form.code),
        gateway: normalizeOpaque(form.gateway),
        maxAmount: form.maxAmount,
        minAmount: form.minAmount,
        name: normalizeDisplay(form.name),
        secret: form.secret,
        status: form.status,
        title: normalizeDisplay(form.title),
      };
      await (editingId.value
        ? updateDepositChannel(editingId.value, data)
        : createDepositChannel(data));
    } else if (props.kind === 'deposit-amount') {
      const data = { amount: form.amount, gift: form.gift };
      await (editingId.value
        ? updateDepositAmountOption(editingId.value, data)
        : createDepositAmountOption(data));
    } else if (props.kind === 'withdrawal-bank') {
      const data = {
        code: normalizeOpaque(form.code),
        name: normalizeDisplay(form.name),
        status: form.status,
      };
      await (editingId.value
        ? updateWithdrawalBank(editingId.value, data)
        : createWithdrawalBank(data));
    } else if (editingId.value) {
      await updateWithdrawalAmountOption(editingId.value, form.amount);
    } else {
      await createWithdrawalAmountOption(form.amount);
    }
    initialForm.value = serializeForm();
    dialogOpen.value = false;
    ElMessage.success($t('page.finance.messages.saved'));
    await load();
  } finally {
    saving.value = false;
  }
}

async function remove(row: Record<string, unknown>) {
  const current = findRow(row);
  if (!current) return;
  try {
    await ElMessageBox.confirm(
      $t('page.finance.messages.removeConfirm'),
      $t('page.finance.common.remove'),
      { type: 'warning' },
    );
  } catch {
    return;
  }
  if (props.kind === 'deposit-channel') {
    await removeDepositChannel(current.id);
  } else if (props.kind === 'deposit-amount') {
    await removeDepositAmountOption(current.id);
  } else if (props.kind === 'withdrawal-bank') {
    await removeWithdrawalBank(current.id);
  } else {
    await removeWithdrawalAmountOption(current.id);
  }
  ElMessage.success($t('page.finance.messages.removed'));
  await load();
}

async function beforeClose(done: () => void) {
  if (serializeForm() === initialForm.value) {
    done();
    return;
  }
  try {
    await ElMessageBox.confirm(
      $t('page.rbacCommon.unsavedConfirm'),
      $t('page.rbacCommon.unsavedTitle'),
      { type: 'warning' },
    );
    done();
  } catch {
    // Keep the editor open.
  }
}

function serializeForm() {
  return JSON.stringify(form);
}

function normalizeDisplay(value: string) {
  return value.trim().replaceAll(/\s+/gu, ' ');
}

function normalizeOpaque(value: string) {
  return value.trim();
}

function findRow(row: Record<string, unknown>) {
  return rows.value.find((item) => item.id === String(row.id));
}

function emptyForm(): CatalogForm {
  return {
    amount: '0.00',
    code: '',
    gateway: '',
    gift: '0.00',
    maxAmount: '0.00',
    minAmount: '0.00',
    name: '',
    secret: '',
    status: true,
    title: '',
  };
}

onMounted(load);
</script>

<template>
  <Page>
    <section class="finance-catalog">
      <header class="finance-catalog__header">
        <h1>{{ $t(titleKey) }}</h1>
        <ElButton
          v-access:code="createAccessCode"
          type="primary"
          @click="openCreate"
        >
          {{ $t('page.finance.common.create') }}
        </ElButton>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
      </ElAlert>

      <ElTable
        v-else
        v-loading="loading"
        :data="rows"
        :empty-text="$t('page.finance.common.empty')"
        row-key="id"
      >
        <ElTableColumn prop="id" label="ID" width="90" />
        <ElTableColumn
          v-if="isChannel"
          prop="title"
          :label="$t('page.finance.fields.title')"
        />
        <ElTableColumn
          v-if="isChannel || isBank"
          prop="name"
          :label="$t('page.finance.fields.name')"
        />
        <ElTableColumn
          v-if="isChannel || isBank"
          prop="code"
          :label="$t('page.finance.fields.code')"
        />
        <ElTableColumn
          v-if="isAmount"
          prop="amount"
          :label="$t('page.finance.fields.amount')"
        />
        <ElTableColumn
          v-if="kind === 'deposit-amount'"
          prop="gift"
          :label="$t('page.finance.fields.gift')"
        />
        <ElTableColumn
          v-if="isChannel"
          prop="minAmount"
          :label="$t('page.finance.fields.minimum')"
        />
        <ElTableColumn
          v-if="isChannel"
          prop="maxAmount"
          :label="$t('page.finance.fields.maximum')"
        />
        <ElTableColumn
          v-if="isChannel || isBank"
          :label="$t('page.finance.fields.status')"
          width="100"
        >
          <template #default="{ row }">
            {{
              $t(
                row.status
                  ? 'page.rbacCommon.enabled'
                  : 'page.rbacCommon.disabled',
              )
            }}
          </template>
        </ElTableColumn>
        <ElTableColumn
          v-if="isAmount || isChannel"
          :label="$t('page.finance.fields.updated')"
          width="180"
        >
          <template #default="{ row }">
            {{ formatDateTime(row.updateTime || row.createTime) }}
          </template>
        </ElTableColumn>
        <ElTableColumn
          :label="$t('page.rbacCommon.actions')"
          fixed="right"
          width="170"
        >
          <template #default="{ row }">
            <ElButton
              v-access:code="updateAccessCode"
              link
              type="primary"
              @click="openEdit(row)"
            >
              {{ $t('page.rbacCommon.edit') }}
            </ElButton>
            <ElButton
              v-access:code="removeAccessCode"
              link
              type="danger"
              @click="remove(row)"
            >
              {{ $t('page.rbacCommon.remove') }}
            </ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <ElDialog
        v-model="dialogOpen"
        :before-close="beforeClose"
        :title="
          $t(
            editingId
              ? 'page.finance.common.edit'
              : 'page.finance.common.create',
          )
        "
        width="min(92vw, 640px)"
      >
        <ElForm ref="formRef" :model="form" :rules="rules" label-position="top">
          <template v-if="isChannel">
            <ElFormItem prop="title" :label="$t('page.finance.fields.title')">
              <ElInput v-model="form.title" maxlength="100" />
            </ElFormItem>
            <ElFormItem prop="name" :label="$t('page.finance.fields.name')">
              <ElInput v-model="form.name" maxlength="100" />
            </ElFormItem>
            <ElFormItem
              prop="gateway"
              :label="$t('page.finance.fields.gateway')"
            >
              <ElInput v-model="form.gateway" maxlength="2048" />
            </ElFormItem>
            <ElFormItem prop="code" :label="$t('page.finance.fields.code')">
              <ElInput
                v-model="form.code"
                :disabled="Boolean(editingId)"
                maxlength="128"
              />
            </ElFormItem>
            <ElFormItem prop="secret" :label="$t('page.finance.fields.secret')">
              <ElInput
                v-model="form.secret"
                maxlength="4000"
                show-password
                type="password"
              />
            </ElFormItem>
            <ElFormItem
              prop="minAmount"
              :label="$t('page.finance.fields.minimum')"
            >
              <ElInput v-model="form.minAmount" inputmode="decimal" />
            </ElFormItem>
            <ElFormItem
              prop="maxAmount"
              :label="$t('page.finance.fields.maximum')"
            >
              <ElInput v-model="form.maxAmount" inputmode="decimal" />
            </ElFormItem>
          </template>
          <template v-else-if="isBank">
            <ElFormItem prop="name" :label="$t('page.finance.fields.name')">
              <ElInput v-model="form.name" maxlength="100" />
            </ElFormItem>
            <ElFormItem prop="code" :label="$t('page.finance.fields.code')">
              <ElInput
                v-model="form.code"
                :disabled="Boolean(editingId)"
                maxlength="191"
              />
            </ElFormItem>
          </template>
          <template v-else>
            <ElFormItem prop="amount" :label="$t('page.finance.fields.amount')">
              <ElInput v-model="form.amount" inputmode="decimal" />
            </ElFormItem>
            <ElFormItem
              v-if="kind === 'deposit-amount'"
              prop="gift"
              :label="$t('page.finance.fields.gift')"
            >
              <ElInput v-model="form.gift" inputmode="decimal" />
            </ElFormItem>
          </template>
          <ElFormItem
            v-if="isChannel || isBank"
            :label="$t('page.finance.fields.status')"
          >
            <ElSwitch v-model="form.status" />
          </ElFormItem>
        </ElForm>
        <template #footer>
          <ElButton @click="dialogOpen = false">
            {{ $t('page.rbacCommon.cancel') }}
          </ElButton>
          <ElButton type="primary" :loading="saving" @click="save">
            {{ $t('page.rbacCommon.save') }}
          </ElButton>
        </template>
      </ElDialog>
    </section>
  </Page>
</template>

<style scoped>
.finance-catalog {
  display: grid;
  gap: 1rem;
  padding: 1.5rem;
}

.finance-catalog__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.finance-catalog__header h1 {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}
</style>
