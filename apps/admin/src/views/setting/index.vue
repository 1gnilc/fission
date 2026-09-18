<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';

import { computed, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';
import { isEqual } from '@vben/utils';
import {
  Decimal,
  hasAtMostDecimalPlaces,
  toPlainString,
} from '@vben/utils/decimal';

import { ElAlert, ElButton, ElMessage } from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { useVbenForm, z } from '#/adapter/form';
import { getRegSetting, updateRegSetting } from '#/api/setting';
import { $t } from '#/locales';
import { AMOUNT_INPUT_PATTERN } from '#/utils/amount';

/** 注册赠金及正常注册来源国家的编辑表单。 */
interface SettingForm {
  /** 正常国家的 ISO 两位代码集合；非空时仅注册与活动国家均为有效代码且均不在集合内才提示异常，空集合关闭提示。 */
  normalRegistrationCountryCodes: string[];
  /** 成功注册时一次性发放的赠金，NGN 十进制字符串，最多两位有效小数。 */
  regGiftAmount: string;
}

const COUNTRY_CODE_PATTERN = /^[A-Za-z]{2}$/u;

const initialValues = ref<SettingForm>();
const currentValues = ref<SettingForm>();
const loading = ref(false);
const saving = ref(false);
const loadFailed = ref(false);

const schema: VbenFormSchema<SettingForm>[] = [
  {
    component: 'Select',
    componentProps: {
      allowCreate: true,
      filterable: true,
      multiple: true,
      options: [],
      reserveKeyword: false,
    },
    fieldName: 'normalRegistrationCountryCodes',
    label: $t('regSetting.form.normalRegistrationCountryCodes'),
    rules: z.array(
      z.string().regex(COUNTRY_CODE_PATTERN, {
        message: $t('regSetting.validation.normalRegistrationCountryCodes'),
      }),
    ),
  },
  {
    component: 'Input',
    componentProps: {
      inputmode: 'decimal',
      min: '0',
      step: '0.01',
      type: 'number',
    },
    fieldName: 'regGiftAmount',
    label: $t('regSetting.form.giftAmount'),
    rules: z
      .string()
      .refine(
        (value) =>
          AMOUNT_INPUT_PATTERN.test(value) && hasAtMostDecimalPlaces(value),
        {
          message: $t('regSetting.validation.giftAmount'),
        },
      ),
  },
];

const [Form, formApi] = useVbenForm<SettingForm>({
  handleValuesChange(values) {
    currentValues.value = {
      normalRegistrationCountryCodes:
        values.normalRegistrationCountryCodes ?? [],
      regGiftAmount: values.regGiftAmount ?? '',
    };
  },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const dirty = computed(() => {
  if (!initialValues.value || !currentValues.value) return false;
  return !isEqual(canonicalizeForm(currentValues.value), initialValues.value);
});

function normalizeCountryCodes(values: string[]) {
  return [...new Set(values.map((value) => value.toUpperCase()))].toSorted();
}

function canonicalizeForm(values: SettingForm): SettingForm {
  return {
    normalRegistrationCountryCodes: normalizeCountryCodes(
      values.normalRegistrationCountryCodes,
    ),
    regGiftAmount:
      (AMOUNT_INPUT_PATTERN.test(values.regGiftAmount) &&
      hasAtMostDecimalPlaces(values.regGiftAmount)
        ? toPlainString(new Decimal(values.regGiftAmount))
        : undefined) ?? values.regGiftAmount,
  };
}

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const setting = await getRegSetting();
    const values = canonicalizeForm(setting);
    initialValues.value = structuredClone(values);
    currentValues.value = structuredClone(values);
    await formApi.setValues(values, false);
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (loading.value || saving.value) return;
  saving.value = true;
  try {
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues<SettingForm>();
    const candidate = canonicalizeForm(values);
    if (
      !(AMOUNT_INPUT_PATTERN.test(values.regGiftAmount) &&
      hasAtMostDecimalPlaces(values.regGiftAmount)
        ? toPlainString(new Decimal(values.regGiftAmount))
        : undefined) ||
      isEqual(candidate, initialValues.value)
    )
      return;

    await updateRegSetting(candidate);
    initialValues.value = structuredClone(candidate);
    currentValues.value = structuredClone(candidate);
    await formApi.setValues(candidate, false);
    ElMessage.success($t('regSetting.messages.saveSuccess'));
  } finally {
    saving.value = false;
  }
}

onBeforeRouteLeave(() => confirmDiscardChanges(dirty.value));

onMounted(load);
</script>

<template>
  <Page>
    <section class="setting-page">
      <header class="setting-page__header">
        <h1>{{ $t('regSetting.title') }}</h1>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('regSetting.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">
          {{ $t('regSetting.actions.retry') }}
        </ElButton>
      </ElAlert>

      <div v-else v-loading="loading || saving" class="setting-page__form">
        <Form
          :common-config="{
            componentProps: { class: 'w-full' },
            disabled: loading || saving,
          }"
        />
        <div class="setting-page__actions">
          <ElButton
            v-access:code="'setting:reg:update'"
            type="primary"
            :disabled="!dirty || loading || saving"
            :loading="saving"
            @click="save"
          >
            {{ $t('rbacCommon.save') }}
          </ElButton>
        </div>
      </div>
    </section>
  </Page>
</template>

<style scoped src="./components/setting-page-layout.css"></style>
