<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { computed, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElAlert, ElMessage, ElMessageBox } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { getRegSetting, updateRegSetting } from '#/api';
import { $t } from '#/locales';

interface SettingForm {
  regGiftAmount: string;
}

const AMOUNT_PATTERN = /^(?:0|[1-9]\d{0,16})(?:\.\d{1,2})?$/;

const initialAmount = ref('');
const currentAmount = ref('');
const loading = ref(false);
const saving = ref(false);
const loadFailed = ref(false);

const schema: VbenFormSchema<SettingForm>[] = [
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      maxlength: 20,
    },
    fieldName: 'regGiftAmount',
    label: $t('page.regSetting.form.giftAmount'),
    rules: z.string().regex(AMOUNT_PATTERN, {
      message: $t('page.regSetting.validation.giftAmount'),
    }),
  },
];

const [Form, formApi] = useVbenForm<SettingForm>({
  commonConfig: { componentProps: { class: 'w-full' } },
  handleValuesChange(values) {
    currentAmount.value = values.regGiftAmount ?? '';
  },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const dirty = computed(
  () => canonicalAmount(currentAmount.value) !== initialAmount.value,
);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const setting = await getRegSetting();
    initialAmount.value = setting.regGiftAmount;
    currentAmount.value = setting.regGiftAmount;
    await formApi.setValues(setting, false);
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function save() {
  const { valid } = await formApi.validate();
  if (!valid) return;
  const values = await formApi.getValues<SettingForm>();
  const amount = canonicalAmount(values.regGiftAmount);
  if (!amount || amount === initialAmount.value) return;

  saving.value = true;
  try {
    await updateRegSetting({ regGiftAmount: amount });
    initialAmount.value = amount;
    currentAmount.value = amount;
    await formApi.setValues({ regGiftAmount: amount }, false);
    ElMessage.success($t('page.regSetting.messages.saveSuccess'));
  } finally {
    saving.value = false;
  }
}

onBeforeRouteLeave(async () => {
  if (!dirty.value) return true;
  try {
    await ElMessageBox.confirm(
      $t('page.rbacCommon.unsavedConfirm'),
      $t('page.rbacCommon.unsavedTitle'),
      {
        cancelButtonText: $t('page.rbacCommon.keepEditing'),
        confirmButtonText: $t('page.rbacCommon.discard'),
        type: 'warning',
      },
    );
    return true;
  } catch {
    return false;
  }
});

function canonicalAmount(value: string) {
  const normalized = value.trim();
  if (!AMOUNT_PATTERN.test(normalized)) return normalized;
  const [integer, fraction = ''] = normalized.split('.');
  return `${integer}.${fraction.padEnd(2, '0')}`;
}

onMounted(load);
</script>

<template>
  <Page>
    <div class="reg-setting mx-auto w-full max-w-3xl px-4 py-6 sm:px-6">
      <div class="reg-setting__header mb-6 border-b pb-4">
        <h1 class="text-xl font-semibold">
          {{ $t('page.regSetting.title') }}
        </h1>
      </div>

      <ElAlert
        v-if="loadFailed"
        class="mb-5"
        :title="$t('page.regSetting.messages.loadFailed')"
        type="error"
        show-icon
      >
        <template #default>
          <VbenButton size="sm" variant="outline" @click="load">
            <IconifyIcon icon="lucide:refresh-cw" class="mr-2 size-4" />
            {{ $t('page.regSetting.actions.retry') }}
          </VbenButton>
        </template>
      </ElAlert>

      <div v-else v-loading="loading" class="reg-setting__form max-w-md">
        <Form />
        <div class="mt-5 flex justify-end">
          <VbenButton
            v-access:code="'setting:reg:update'"
            :disabled="!dirty || loading"
            :loading="saving"
            @click="save"
          >
            <IconifyIcon icon="lucide:save" class="mr-2 size-4" />
            {{ $t('page.rbacCommon.save') }}
          </VbenButton>
        </div>
      </div>
    </div>
  </Page>
</template>
