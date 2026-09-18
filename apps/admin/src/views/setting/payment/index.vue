<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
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
import { getPaymentSetting, updatePaymentSetting } from '#/api/setting';
import { $t } from '#/locales';

/** 充值返回来源白名单编辑表单。 */
interface PaymentSettingFormValues {
  /** 按行编辑的收银台返回来源地址；提交必须包含非空合法来源，尚未配置时表单显示为空。 */
  redirectOrigins: string;
}

const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const redirectOriginsError = ref('');
const initialValue = ref('');
const form = reactive<PaymentSettingFormValues>(emptyForm());
const dirty = computed(() => serialize() !== initialValue.value);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    Object.assign(form, emptyForm());
    const setting = await getPaymentSetting();
    form.redirectOrigins = setting.redirectOrigins
      ? setting.redirectOrigins.split(',').join('\n')
      : '';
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
    const redirectOrigins = normalizeOrigins(submittedValues.redirectOrigins);
    if (redirectOrigins === undefined) {
      redirectOriginsError.value = $t(
        'finance.validation.redirectOriginsInvalid',
      );
      return;
    }

    await updatePaymentSetting({ redirectOrigins });
    initialValue.value = JSON.stringify(submittedValues);
    ElMessage.success($t('finance.messages.saved'));
  } finally {
    saving.value = false;
  }
}

/** 按允许的源地址协议校验并提取 origin，拒绝重复源；路径、查询和用户凭证不属于重定向源白名单。 */
function normalizeOrigins(value: string) {
  const candidates = value
    .split(/\r?\n/u)
    .map((origin) => origin.trim())
    .filter(Boolean);
  if (candidates.length === 0) return undefined;

  const origins = new Set<string>();
  for (const candidate of candidates) {
    try {
      const url = new URL(candidate);
      const loopback =
        url.hostname === 'localhost' || url.hostname === '127.0.0.1';
      const allowedProtocol =
        url.protocol === 'https:' || (url.protocol === 'http:' && loopback);
      const isOriginOnly =
        !url.username && !url.password && !url.search && url.pathname === '/';
      if (!allowedProtocol || !isOriginOnly || origins.has(url.origin)) {
        return undefined;
      }
      origins.add(url.origin);
    } catch {
      return undefined;
    }
  }
  return [...origins].join(',');
}

function emptyForm(): PaymentSettingFormValues {
  return { redirectOrigins: '' };
}

function serialize() {
  return JSON.stringify(form);
}

onBeforeRouteLeave(() => confirmDiscardChanges(dirty.value));
onMounted(load);
watch(
  () => form.redirectOrigins,
  () => {
    redirectOriginsError.value = '';
  },
);
</script>

<template>
  <Page>
    <section class="setting-page">
      <header class="setting-page__header">
        <h1>{{ $t('finance.paymentSetting.title') }}</h1>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">{{ $t('finance.common.retry') }}</ElButton>
      </ElAlert>

      <ElForm
        v-else
        v-loading="loading || saving"
        class="setting-page__form"
        label-position="top"
        :model="form"
        :disabled="loading || saving"
      >
        <ElFormItem
          :error="redirectOriginsError"
          :label="$t('finance.fields.redirectOrigins')"
        >
          <ElInput
            v-model="form.redirectOrigins"
            :placeholder="$t('finance.fields.redirectOriginsHint')"
            :rows="8"
            type="textarea"
          />
        </ElFormItem>

        <div class="setting-page__actions">
          <ElButton
            v-access:code="'setting:payment:update'"
            type="primary"
            :disabled="!dirty || loading || saving"
            :loading="saving"
            @click="save"
          >
            {{ $t('rbacCommon.save') }}
          </ElButton>
        </div>
      </ElForm>
    </section>
  </Page>
</template>

<style scoped src="../components/setting-page-layout.css"></style>
