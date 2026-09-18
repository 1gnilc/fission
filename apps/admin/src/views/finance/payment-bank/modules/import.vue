<script setup lang="ts">
import type { FinanceApi } from '#/api';

import { ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElMessage,
  ElOption,
  ElSelect,
} from 'element-plus';

import { importPaymentBanks } from '#/api';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import {
  defaultPaymentProvider,
  paymentProviderOptions,
} from '../../payment-provider-options';
import {
  MAX_PAYMENT_BANK_IMPORT_FILE_BYTES,
  parsePaymentBankWorkbook,
} from '../import';

const emit = defineEmits<{ success: [] }>();

const ACCEPTED_EXTENSIONS = new Set(['csv', 'ods', 'xls', 'xlsx']);

const fileInput = ref<HTMLInputElement>();
const selectedProvider = ref<FinanceApi.PaymentProvider>(
  defaultPaymentProvider,
);
const mode = ref<FinanceApi.PaymentBankImport['mode']>('normal');
const banks = ref<FinanceApi.PaymentBankImport['banks']>([]);
const selectedFileName = ref('');
const blankRowCount = ref(0);
const parseError = ref('');
const parsing = ref(false);
const saved = ref(false);
let parseSequence = 0;

const [Drawer, drawerApi] = useVbenDrawer({
  closeOnClickModal: false,
  confirmText: $t('page.finance.paymentBank.import'),
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDrawerClose(
      Boolean(
        mode.value !== 'normal' ||
        selectedFileName.value ||
        selectedProvider.value !== defaultPaymentProvider,
      ),
    );
  },
  async onConfirm() {
    if (parsing.value || parseError.value) return;
    if (banks.value.length === 0) {
      parseError.value = $t(
        'page.finance.paymentBank.messages.selectFileRequired',
      );
      return;
    }
    drawerApi.lock();
    try {
      const result = await importPaymentBanks({
        mode: mode.value,
        banks: banks.value,
        provider: selectedProvider.value,
      });
      saved.value = true;
      ElMessage.success(
        $t('page.finance.paymentBank.messages.imported', {
          created: result.createdCount,
          merged: result.mergedCount,
          unchanged: result.unchangedCount,
        }),
      );
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) {
      parseSequence++;
      return;
    }
    resetImport();
    drawerApi.setState({ title: $t('page.finance.paymentBank.importTitle') });
  },
});

function resetImport() {
  mode.value = 'normal';
  selectedProvider.value = defaultPaymentProvider;
  banks.value = [];
  selectedFileName.value = '';
  blankRowCount.value = 0;
  parseError.value = '';
  saved.value = false;
}

function chooseFile() {
  fileInput.value?.click();
}

async function onFileSelected(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = '';
  if (!file) return;

  const sequence = ++parseSequence;
  selectedFileName.value = file.name;
  banks.value = [];
  blankRowCount.value = 0;
  parseError.value = '';
  if (!ACCEPTED_EXTENSIONS.has(fileExtension(file.name))) {
    parseError.value = $t('page.finance.paymentBank.messages.fileTypeInvalid');
    return;
  }
  if (file.size > MAX_PAYMENT_BANK_IMPORT_FILE_BYTES) {
    parseError.value = $t('page.finance.paymentBank.messages.fileTooLarge');
    return;
  }

  parsing.value = true;
  try {
    const result = parsePaymentBankWorkbook(
      await file.arrayBuffer(),
      fileExtension(file.name),
    );
    if (sequence !== parseSequence) return;
    banks.value = result.banks;
    blankRowCount.value = result.blankRowCount;
    if (result.invalidRows.length > 0) {
      parseError.value = $t(
        'page.finance.paymentBank.messages.incompleteRows',
        { rows: result.invalidRows.join(', ') },
      );
    } else if (result.tooMany) {
      parseError.value = $t('page.finance.paymentBank.messages.tooManyRows');
    } else if (result.banks.length === 0) {
      parseError.value = $t('page.finance.paymentBank.messages.noRows');
    }
  } catch {
    if (sequence === parseSequence) {
      parseError.value = $t('page.finance.paymentBank.messages.parseFailed');
    }
  } finally {
    if (sequence === parseSequence) parsing.value = false;
  }
}

function fileExtension(name: string) {
  return name.split('.').pop()?.toLocaleLowerCase() ?? '';
}
</script>

<template>
  <Drawer class="w-full sm:max-w-2xl">
    <ElAlert
      :title="$t('page.finance.paymentBank.formatHint')"
      class="payment-bank-import__alert"
      show-icon
      type="info"
    />

    <label class="payment-bank-import__label">
      {{ $t('page.finance.fields.provider') }}
    </label>
    <ElSelect
      v-model="selectedProvider"
      class="w-full"
      :placeholder="$t('page.finance.fields.provider')"
    >
      <ElOption
        v-for="option in paymentProviderOptions"
        :key="option.value"
        :label="option.label"
        :value="option.value"
      />
    </ElSelect>

    <label class="payment-bank-import__label mt-4">
      {{ $t('page.finance.paymentBank.importMode') }}
    </label>
    <ElSelect
      v-model="mode"
      class="w-full"
      :aria-label="$t('page.finance.paymentBank.importMode')"
    >
      <ElOption
        value="normal"
        :label="$t('page.finance.paymentBank.normalImport')"
      />
      <ElOption
        value="overwrite"
        :label="$t('page.finance.paymentBank.overwriteImport')"
      />
    </ElSelect>
    <ElAlert
      v-if="mode === 'overwrite'"
      :title="$t('page.finance.paymentBank.overwriteHint')"
      class="payment-bank-import__alert"
      type="info"
      show-icon
    />

    <div class="payment-bank-import__file">
      <input
        ref="fileInput"
        accept=".xlsx,.xls,.csv,.ods"
        class="payment-bank-import__file-input"
        type="file"
        @change="onFileSelected"
      />
      <ElButton :loading="parsing" @click="chooseFile">
        {{ $t('page.finance.paymentBank.selectFile') }}
      </ElButton>
      <span>{{
        selectedFileName || $t('page.finance.paymentBank.noFile')
      }}</span>
    </div>

    <ElAlert
      v-if="parseError"
      :title="parseError"
      class="payment-bank-import__alert"
      show-icon
      type="error"
    />

    <ElDescriptions v-if="selectedFileName" :column="1" border>
      <ElDescriptionsItem :label="$t('page.finance.paymentBank.parsedRows')">
        {{
          $t('page.finance.paymentBank.messages.parsedCount', {
            count: banks.length,
          })
        }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        :label="$t('page.finance.paymentBank.filteredBlankRows')"
      >
        {{ blankRowCount }}
      </ElDescriptionsItem>
    </ElDescriptions>
  </Drawer>
</template>

<style scoped>
.payment-bank-import__file {
  display: flex;
  gap: 0.75rem;
  align-items: center;
  margin: 1rem 0;
}

.payment-bank-import__label {
  display: block;
  margin-bottom: 0.5rem;
}

.payment-bank-import__file-input {
  display: none;
}

.payment-bank-import__alert {
  margin: 1rem 0;
}
</style>
