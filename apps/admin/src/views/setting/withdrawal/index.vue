<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';
import {
  Decimal,
  hasAtMostDecimalPlaces,
  toPlainString,
} from '@vben/utils/decimal';

import {
  ElAlert,
  ElButton,
  ElCheckbox,
  ElCheckboxGroup,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElOption,
  ElSelect,
  ElSwitch,
  ElTimePicker,
} from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import {
  getWithdrawalSetting,
  SettingApi,
  updateWithdrawalSetting,
} from '#/api/setting';
import { $t } from '#/locales';
import { AMOUNT_INPUT_PATTERN } from '#/utils/amount';

import { useSettingScheduleOptions } from '../setting-schedule-options';

const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const initialValue = ref('');
const form = reactive<SettingApi.WithdrawalSettingInput>(emptyForm());
const dirty = computed(() => serialize() !== initialValue.value);
const { timeZoneOptions, weekdayOptions } = useSettingScheduleOptions();

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    Object.assign(form, emptyForm());
    Object.assign(form, await getWithdrawalSetting());
    initialValue.value = serialize();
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
    if (!dirty.value) return;
    if (
      form.submissionWindowEnabled &&
      (form.submissionWeekdays.length === 0 ||
        !form.submissionStart ||
        !form.submissionEnd ||
        form.submissionStart >= form.submissionEnd)
    ) {
      ElMessage.error($t('page.finance.validation.submissionWindowInvalid'));
      return;
    }

    const minAmount =
      AMOUNT_INPUT_PATTERN.test(form.minAmount) &&
      hasAtMostDecimalPlaces(form.minAmount, 0) &&
      new Decimal(form.minAmount).gt(0)
        ? toPlainString(new Decimal(form.minAmount), 0)
        : undefined;
    const maxAmount =
      AMOUNT_INPUT_PATTERN.test(form.maxAmount) &&
      hasAtMostDecimalPlaces(form.maxAmount, 0) &&
      new Decimal(form.maxAmount).gt(0)
        ? toPlainString(new Decimal(form.maxAmount), 0)
        : undefined;
    if (minAmount === undefined || maxAmount === undefined) {
      ElMessage.error($t('page.finance.validation.positiveIntegerAmount'));
      return;
    }

    const submittedValues = {
      feeRate: form.feeRate,
      maxAmount,
      minAmount,
      submissionEnd: form.submissionEnd,
      submissionStart: form.submissionStart,
      submissionTimeZone: form.submissionTimeZone,
      submissionWeekdays: [...form.submissionWeekdays],
      submissionWindowEnabled: form.submissionWindowEnabled,
    };
    await updateWithdrawalSetting(submittedValues);
    form.minAmount = minAmount;
    form.maxAmount = maxAmount;
    initialValue.value = JSON.stringify(submittedValues);
    ElMessage.success($t('page.finance.messages.saved'));
  } finally {
    saving.value = false;
  }
}

function emptyForm(): SettingApi.WithdrawalSettingInput {
  return {
    feeRate: '0.00',
    maxAmount: '0',
    minAmount: '0',
    submissionEnd: '12:00',
    submissionStart: '09:00',
    submissionTimeZone: 'Africa/Lagos',
    submissionWeekdays: [],
    submissionWindowEnabled: true,
  };
}

function serialize() {
  return JSON.stringify(form);
}

onBeforeRouteLeave(() => confirmDiscardChanges(dirty.value));
onMounted(load);
</script>

<template>
  <Page>
    <section class="setting-page">
      <header class="setting-page__header">
        <h1>{{ $t('page.finance.withdrawalSetting.title') }}</h1>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
      </ElAlert>

      <ElForm
        v-else
        v-loading="loading || saving"
        class="setting-page__form"
        label-position="top"
        :model="form"
        :disabled="loading || saving"
      >
        <ElFormItem :label="$t('page.finance.fields.feeRate')">
          <ElInput
            v-model="form.feeRate"
            :max="100"
            :min="0"
            inputmode="decimal"
            step="0.01"
            type="number"
          >
            <template #append>%</template>
          </ElInput>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.minimum')">
          <ElInput
            v-model="form.minAmount"
            :min="1"
            inputmode="numeric"
            step="1"
            type="number"
          />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.maximum')">
          <ElInput
            v-model="form.maxAmount"
            :min="1"
            inputmode="numeric"
            step="1"
            type="number"
          />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.submissionWindowEnabled')">
          <ElSwitch v-model="form.submissionWindowEnabled" />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.allowedWeekdays')">
          <ElCheckboxGroup v-model="form.submissionWeekdays">
            <ElCheckbox
              v-for="option in weekdayOptions"
              :key="option.value"
              :value="option.value"
            >
              {{ option.label }}
            </ElCheckbox>
          </ElCheckboxGroup>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.submissionStart')">
          <ElTimePicker
            v-model="form.submissionStart"
            format="HH:mm"
            value-format="HH:mm"
          />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.submissionEnd')">
          <ElTimePicker
            v-model="form.submissionEnd"
            format="HH:mm"
            value-format="HH:mm"
          />
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.timeZone')">
          <ElSelect v-model="form.submissionTimeZone" filterable>
            <ElOption
              v-for="option in timeZoneOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </ElSelect>
        </ElFormItem>

        <div class="setting-page__actions">
          <ElButton
            v-access:code="'setting:withdrawal:update'"
            type="primary"
            :disabled="!dirty || loading || saving"
            :loading="saving"
            @click="save"
          >
            {{ $t('page.rbacCommon.save') }}
          </ElButton>
        </div>
      </ElForm>
    </section>
  </Page>
</template>

<style scoped src="../components/setting-page-layout.css"></style>
