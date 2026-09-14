<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElCheckbox,
  ElCheckboxGroup,
  ElForm,
  ElFormItem,
  ElMessage,
  ElOption,
  ElSelect,
} from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import { getWorkSetting, SettingApi, updateWorkSetting } from '#/api/setting';
import { $t } from '#/locales';

import { useSettingScheduleOptions } from '../setting-schedule-options';

const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const initialValue = ref('');
const form = reactive<SettingApi.WorkSetting>(emptyForm());
const dirty = computed(() => serialize() !== initialValue.value);
const { timeZoneOptions, weekdayOptions } = useSettingScheduleOptions();

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    Object.assign(form, emptyForm());
    Object.assign(form, await getWorkSetting());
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

    const submittedValues = {
      ...form,
      allowedWeekdays: [...form.allowedWeekdays],
    };
    await updateWorkSetting(submittedValues);
    initialValue.value = JSON.stringify(submittedValues);
    ElMessage.success($t('page.finance.messages.saved'));
  } finally {
    saving.value = false;
  }
}

function emptyForm(): SettingApi.WorkSetting {
  return { allowedWeekdays: [], timeZone: 'Africa/Lagos' };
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
        <h1>{{ $t('page.finance.workSetting.title') }}</h1>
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
        <ElFormItem :label="$t('page.finance.fields.allowedWeekdays')">
          <ElCheckboxGroup v-model="form.allowedWeekdays">
            <ElCheckbox
              v-for="option in weekdayOptions"
              :key="option.value"
              :value="option.value"
            >
              {{ option.label }}
            </ElCheckbox>
          </ElCheckboxGroup>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.timeZone')">
          <ElSelect v-model="form.timeZone" filterable>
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
            v-access:code="'setting:work:update'"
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
