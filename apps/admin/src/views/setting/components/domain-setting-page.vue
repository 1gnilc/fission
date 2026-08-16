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
  ElMessageBox,
  ElTimePicker,
} from 'element-plus';

import {
  getPaymentSetting,
  getReferralLevelSetting,
  getWithdrawalSetting,
  updatePaymentSetting,
  updateReferralLevelSetting,
  updateWithdrawalSetting,
} from '#/api';
import { $t } from '#/locales';

type SettingKind = 'payment' | 'referral-level' | 'withdrawal';

interface DomainSettingForm {
  feeRate: string;
  level1Rate: string;
  level2Rate: string;
  level3Rate: string;
  maxAmount: string;
  minAmount: string;
  processingEnd: string;
  processingStart: string;
  redirectOrigins: string;
}

const props = defineProps<{ kind: SettingKind }>();
const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const redirectOriginsError = ref('');
const initialValue = ref('');
const form = reactive<DomainSettingForm>(emptyForm());
const titleKey = computed(
  () =>
    ({
      payment: 'page.finance.paymentSetting.title',
      'referral-level': 'page.finance.referralLevelSetting.title',
      withdrawal: 'page.finance.withdrawalSetting.title',
    })[props.kind],
);
const updateAccessCode = computed(
  () =>
    ({
      payment: 'setting:payment:update',
      'referral-level': 'setting:referral-level:update',
      withdrawal: 'setting:withdrawal:update',
    })[props.kind],
);
const dirty = computed(() => serialize() !== initialValue.value);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    Object.assign(form, emptyForm());
    if (props.kind === 'payment') {
      const setting = await getPaymentSetting();
      form.redirectOrigins = setting.redirectOrigins
        ? setting.redirectOrigins.split(',').join('\n')
        : '';
    } else if (props.kind === 'withdrawal') {
      Object.assign(form, await getWithdrawalSetting());
    } else {
      Object.assign(form, await getReferralLevelSetting());
    }
    initialValue.value = serialize();
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!dirty.value) return;
  let redirectOrigins = '';
  if (props.kind === 'payment') {
    const normalizedOrigins = normalizeOrigins(form.redirectOrigins);
    if (normalizedOrigins === undefined) {
      redirectOriginsError.value = $t(
        'page.finance.validation.redirectOriginsInvalid',
      );
      return;
    }
    redirectOrigins = normalizedOrigins;
  }
  saving.value = true;
  try {
    if (props.kind === 'payment') {
      await updatePaymentSetting({
        redirectOrigins,
      });
    } else if (props.kind === 'withdrawal') {
      await updateWithdrawalSetting({
        feeRate: form.feeRate,
        maxAmount: form.maxAmount,
        minAmount: form.minAmount,
        processingEnd: form.processingEnd,
        processingStart: form.processingStart,
      });
    } else {
      await updateReferralLevelSetting({
        level1Rate: form.level1Rate,
        level2Rate: form.level2Rate,
        level3Rate: form.level3Rate,
      });
    }
    initialValue.value = serialize();
    ElMessage.success($t('page.finance.messages.saved'));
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
      { type: 'warning' },
    );
    return true;
  } catch {
    return false;
  }
});

function serialize() {
  return JSON.stringify(form);
}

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
        !url.username &&
        !url.password &&
        !url.search &&
        !url.hash &&
        url.pathname === '/';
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

function emptyForm(): DomainSettingForm {
  return {
    feeRate: '0.00',
    level1Rate: '0.00',
    level2Rate: '0.00',
    level3Rate: '0.00',
    maxAmount: '0.00',
    minAmount: '0.00',
    processingEnd: '00:00',
    processingStart: '00:00',
    redirectOrigins: '',
  };
}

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
    <section class="domain-setting">
      <header class="domain-setting__header">
        <h1>{{ $t(titleKey) }}</h1>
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
        v-loading="loading"
        class="domain-setting__form"
        label-position="top"
        :model="form"
      >
        <ElFormItem
          v-if="kind === 'payment'"
          :error="redirectOriginsError"
          :label="$t('page.finance.fields.redirectOrigins')"
        >
          <ElInput
            v-model="form.redirectOrigins"
            :placeholder="$t('page.finance.fields.redirectOriginsHint')"
            :rows="8"
            type="textarea"
          />
        </ElFormItem>

        <template v-else-if="kind === 'withdrawal'">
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
              :min="0"
              inputmode="decimal"
              step="0.01"
              type="number"
            />
          </ElFormItem>
          <ElFormItem :label="$t('page.finance.fields.maximum')">
            <ElInput
              v-model="form.maxAmount"
              :min="0"
              inputmode="decimal"
              step="0.01"
              type="number"
            />
          </ElFormItem>
          <ElFormItem :label="$t('page.finance.fields.processingStart')">
            <ElTimePicker
              v-model="form.processingStart"
              format="HH:mm"
              value-format="HH:mm"
            />
          </ElFormItem>
          <ElFormItem :label="$t('page.finance.fields.processingEnd')">
            <ElTimePicker
              v-model="form.processingEnd"
              format="HH:mm"
              value-format="HH:mm"
            />
          </ElFormItem>
        </template>

        <template v-else>
          <ElFormItem
            :label="$t('page.finance.fields.levelRate', { level: 1 })"
          >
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
          <ElFormItem
            :label="$t('page.finance.fields.levelRate', { level: 2 })"
          >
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
          <ElFormItem
            :label="$t('page.finance.fields.levelRate', { level: 3 })"
          >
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
        </template>

        <div class="domain-setting__actions">
          <ElButton
            v-access:code="updateAccessCode"
            type="primary"
            :disabled="!dirty"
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

<style scoped>
.domain-setting {
  display: grid;
  gap: 1rem;
  max-width: 48rem;
  padding: 1.5rem;
}

.domain-setting__header h1 {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.domain-setting__form {
  max-width: 36rem;
}

.domain-setting__actions {
  display: flex;
  justify-content: flex-end;
}
</style>
