<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { SettingApi } from '#/api';

import { computed, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { ElAlert, ElButton, ElMessage, ElMessageBox } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import {
  getCustomerSupportSettings,
  updateCustomerSupportSettings,
} from '#/api';
import { $t } from '#/locales';

interface CustomerSupportForm {
  supportHours: string;
  telegramBotLink: string;
  telegramChannelLink: string;
  telegramSupportLink: string;
  thirdPartySupportScriptUrl: string;
}

const initialValues = ref<CustomerSupportForm>();
const currentValues = ref<CustomerSupportForm>();
const loading = ref(false);
const saving = ref(false);
const loadFailed = ref(false);

const telegramLinkRule = z
  .string()
  .refine((value) => !value || isTelegramLink(value), {
    message: $t('page.customerSupport.validation.telegramLink'),
  });

const schema: VbenFormSchema<CustomerSupportForm>[] = [
  {
    component: 'Input',
    componentProps: { maxlength: 4000 },
    fieldName: 'thirdPartySupportScriptUrl',
    label: $t('page.customerSupport.form.thirdPartySupportScriptUrl'),
    rules: z.string().refine((value) => !value || isHttpUrl(value), {
      message: $t('page.customerSupport.validation.thirdPartySupportScriptUrl'),
    }),
  },
  {
    component: 'Input',
    componentProps: { maxlength: 1000 },
    fieldName: 'telegramBotLink',
    label: $t('page.customerSupport.form.botLink'),
    rules: telegramLinkRule,
  },
  {
    component: 'Input',
    componentProps: { maxlength: 1000 },
    fieldName: 'telegramSupportLink',
    label: $t('page.customerSupport.form.supportLink'),
    rules: telegramLinkRule,
  },
  {
    component: 'Input',
    componentProps: { maxlength: 1000 },
    fieldName: 'telegramChannelLink',
    label: $t('page.customerSupport.form.channelLink'),
    rules: telegramLinkRule,
  },
  {
    component: 'Input',
    componentProps: { maxlength: 1000 },
    fieldName: 'supportHours',
    label: $t('page.customerSupport.form.supportHours'),
    rules: z.string().refine((value) => value.trim().length > 0, {
      message: $t('page.customerSupport.validation.supportHours'),
    }),
  },
];

const [Form, formApi] = useVbenForm<CustomerSupportForm>({
  commonConfig: {
    componentProps: { class: 'w-full' },
    labelWidth: 160,
  },
  handleValuesChange(values) {
    currentValues.value = {
      supportHours: values.supportHours ?? '',
      telegramBotLink: values.telegramBotLink ?? '',
      telegramChannelLink: values.telegramChannelLink ?? '',
      telegramSupportLink: values.telegramSupportLink ?? '',
      thirdPartySupportScriptUrl: values.thirdPartySupportScriptUrl ?? '',
    };
  },
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1',
});

const dirty = computed(
  () =>
    currentValues.value !== undefined &&
    !isEqual(currentValues.value, initialValues.value),
);

function isTelegramLink(value: string) {
  try {
    const url = new URL(value);
    return (
      url.protocol === 'https:' &&
      url.hostname.toLowerCase() === 't.me' &&
      url.username === '' &&
      url.password === '' &&
      url.port === '' &&
      url.pathname !== '/'
    );
  } catch {
    return false;
  }
}

function isHttpUrl(value: string) {
  try {
    const url = new URL(value);
    return (
      (url.protocol === 'http:' || url.protocol === 'https:') &&
      url.hostname.length > 0 &&
      url.username === '' &&
      url.password === ''
    );
  } catch {
    return false;
  }
}

function toForm(
  settings: SettingApi.CustomerSupportSettings,
): CustomerSupportForm {
  return {
    supportHours: settings.supportHours,
    telegramBotLink: settings.telegramBotLink ?? '',
    telegramChannelLink: settings.telegramChannelLink ?? '',
    telegramSupportLink: settings.telegramSupportLink ?? '',
    thirdPartySupportScriptUrl: settings.thirdPartySupportScriptUrl ?? '',
  };
}

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const values = toForm(await getCustomerSupportSettings());
    await formApi.setValues(values, false);
    initialValues.value = structuredClone(values);
    currentValues.value = structuredClone(values);
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function save() {
  const { valid } = await formApi.validate();
  if (!valid) return;
  const values = await formApi.getValues<CustomerSupportForm>();
  if (!dirty.value) return;

  saving.value = true;
  try {
    await updateCustomerSupportSettings({
      supportHours: values.supportHours,
      telegramBotLink: values.telegramBotLink || null,
      telegramChannelLink: values.telegramChannelLink || null,
      telegramSupportLink: values.telegramSupportLink || null,
      thirdPartySupportScriptUrl: values.thirdPartySupportScriptUrl || null,
    });
    initialValues.value = structuredClone(values);
    currentValues.value = structuredClone(values);
    ElMessage.success($t('page.customerSupport.messages.saveSuccess'));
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
        <h1>{{ $t('page.customerSupport.title') }}</h1>
      </header>

      <ElAlert
        v-if="loadFailed"
        :title="$t('page.customerSupport.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">
          {{ $t('page.customerSupport.actions.retry') }}
        </ElButton>
      </ElAlert>

      <div v-else v-loading="loading" class="setting-page__form">
        <Form />
        <div class="setting-page__actions">
          <ElButton
            v-access:code="'setting:customer-support:update'"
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
