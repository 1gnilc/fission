<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { computed, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';

import { ElAlert, ElButton, ElMessage, ElMessageBox } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import { getRegSetting, updateRegSetting } from '#/api';
import { $t } from '#/locales';
import {
  canonicalizeAmount,
  NON_NEGATIVE_AMOUNT_PATTERN,
} from '#/utils/amount';

interface SettingForm {
  regGiftAmount: string;
}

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
      min: '0',
      step: '0.01',
      type: 'number',
    },
    fieldName: 'regGiftAmount',
    label: $t('page.regSetting.form.giftAmount'),
    rules: z.string().regex(NON_NEGATIVE_AMOUNT_PATTERN, {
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
  () => canonicalizeAmount(currentAmount.value) !== initialAmount.value,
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
  const amount = canonicalizeAmount(values.regGiftAmount);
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

onMounted(load);
</script>

<template>
  <Page>
    <section class="setting-page">
      <header class="setting-page__header">
        <h1>{{ $t('page.regSetting.title') }}</h1>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.regSetting.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">
          {{ $t('page.regSetting.actions.retry') }}
        </ElButton>
      </ElAlert>

      <div v-else v-loading="loading" class="setting-page__form">
        <Form />
        <div class="setting-page__actions">
          <ElButton
            v-access:code="'setting:reg:update'"
            type="primary"
            :disabled="!dirty || loading"
            :loading="saving"
            @click="save"
          >
            {{ $t('page.rbacCommon.save') }}
          </ElButton>
        </div>
      </div>
    </section>
  </Page>
</template>

<style scoped src="./components/setting-page-layout.css"></style>
