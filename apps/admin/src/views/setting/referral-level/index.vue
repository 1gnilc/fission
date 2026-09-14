<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
} from 'element-plus';

import { confirmDiscardChanges } from '#/adapter/confirm-discard-changes';
import {
  getReferralLevelSetting,
  SettingApi,
  updateReferralLevelSetting,
} from '#/api/setting';
import { $t } from '#/locales';

const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const initialValue = ref('');
const form = reactive<SettingApi.ReferralLevelSetting>(emptyForm());
const dirty = computed(() => serialize() !== initialValue.value);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    Object.assign(form, emptyForm());
    Object.assign(form, await getReferralLevelSetting());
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

    const submittedValues = { ...form };
    await updateReferralLevelSetting(submittedValues);
    initialValue.value = JSON.stringify(submittedValues);
    ElMessage.success($t('page.finance.messages.saved'));
  } finally {
    saving.value = false;
  }
}

function emptyForm(): SettingApi.ReferralLevelSetting {
  return { level1Rate: '0.00', level2Rate: '0.00', level3Rate: '0.00' };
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
        <h1>{{ $t('page.finance.referralLevelSetting.title') }}</h1>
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
        <ElFormItem :label="$t('page.finance.fields.levelRate', { level: 1 })">
          <ElInput
            v-model="form.level1Rate"
            :max="100"
            :min="0"
            inputmode="decimal"
            step="0.01"
            type="number"
          >
            <template #append>%</template>
          </ElInput>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.levelRate', { level: 2 })">
          <ElInput
            v-model="form.level2Rate"
            :max="100"
            :min="0"
            inputmode="decimal"
            step="0.01"
            type="number"
          >
            <template #append>%</template>
          </ElInput>
        </ElFormItem>
        <ElFormItem :label="$t('page.finance.fields.levelRate', { level: 3 })">
          <ElInput
            v-model="form.level3Rate"
            :max="100"
            :min="0"
            inputmode="decimal"
            step="0.01"
            type="number"
          >
            <template #append>%</template>
          </ElInput>
        </ElFormItem>

        <div class="setting-page__actions">
          <ElButton
            v-access:code="'setting:referral-level:update'"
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
