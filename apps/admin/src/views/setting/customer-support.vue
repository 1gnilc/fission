<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { SettingApi } from '#/api';

import { computed, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { isEqual } from '@vben/utils';

import { ElAlert, ElMessage, ElMessageBox } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import {
  getCustomerSupportSettings,
  updateCustomerSupportSettings,
} from '#/api';
import { $t } from '#/locales';

interface CustomerSupportForm {
  supportHours: string;
  telegramChannelLink: string;
  telegramSupportLink: string;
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
  commonConfig: { componentProps: { class: 'w-full' } },
  handleValuesChange(values) {
    currentValues.value = {
      supportHours: values.supportHours ?? '',
      telegramChannelLink: values.telegramChannelLink ?? '',
      telegramSupportLink: values.telegramSupportLink ?? '',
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

function toForm(
  settings: SettingApi.CustomerSupportSettings,
): CustomerSupportForm {
  return {
    supportHours: settings.supportHours,
    telegramChannelLink: settings.telegramChannelLink ?? '',
    telegramSupportLink: settings.telegramSupportLink ?? '',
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
      telegramChannelLink: values.telegramChannelLink || null,
      telegramSupportLink: values.telegramSupportLink || null,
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
    <div class="customer-support mx-auto w-full max-w-3xl px-4 py-6 sm:px-6">
      <div class="customer-support__header mb-6 border-b pb-4">
        <h1 class="text-xl font-semibold">
          {{ $t('page.customerSupport.title') }}
        </h1>
      </div>

      <ElAlert
        v-if="loadFailed"
        class="mb-5"
        :title="$t('page.customerSupport.messages.loadFailed')"
        type="error"
        show-icon
      >
        <template #default>
          <VbenButton size="sm" variant="outline" @click="load">
            <IconifyIcon icon="lucide:refresh-cw" class="mr-2 size-4" />
            {{ $t('page.customerSupport.actions.retry') }}
          </VbenButton>
        </template>
      </ElAlert>

      <div v-else v-loading="loading" class="customer-support__form max-w-xl">
        <Form />
        <div class="mt-5 flex justify-end">
          <VbenButton
            v-access:code="'setting:customer-support:update'"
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
