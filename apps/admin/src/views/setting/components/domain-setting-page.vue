<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElCheckbox,
  ElCheckboxGroup,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElSwitch,
  ElTimePicker,
} from 'element-plus';

import {
  getComputeWalletSetting,
  getPaymentSetting,
  getReferralLevelSetting,
  getWithdrawalSetting,
  getWorkSetting,
  SettingApi,
  updateComputeWalletSetting,
  updatePaymentSetting,
  updateReferralLevelSetting,
  updateWithdrawalSetting,
  updateWorkSetting,
} from '#/api';
import { $t } from '#/locales';
import { canonicalizePositiveIntegerAmount } from '#/utils/amount';

type SettingKind =
  | 'compute-wallet'
  | 'payment'
  | 'referral-level'
  | 'withdrawal'
  | 'work';

interface DomainSettingForm {
  allowedWeekdays: SettingApi.Weekday[];
  dailyEarningRate: string;
  dailyLimit: string;
  feeRate: string;
  level1Rate: string;
  level2Rate: string;
  level3Rate: string;
  maxAmount: string;
  minAmount: string;
  redirectOrigins: string;
  submissionEnd: string;
  submissionStart: string;
  submissionTimeZone: string;
  submissionWeekdays: SettingApi.Weekday[];
  submissionWindowEnabled: boolean;
  timeZone: string;
}

const props = defineProps<{ kind: SettingKind }>();
const weekdayMessageKeys = {
  FRIDAY: 'page.finance.weekdays.FRIDAY',
  MONDAY: 'page.finance.weekdays.MONDAY',
  SATURDAY: 'page.finance.weekdays.SATURDAY',
  SUNDAY: 'page.finance.weekdays.SUNDAY',
  THURSDAY: 'page.finance.weekdays.THURSDAY',
  TUESDAY: 'page.finance.weekdays.TUESDAY',
  WEDNESDAY: 'page.finance.weekdays.WEDNESDAY',
} as const satisfies Record<SettingApi.Weekday, string>;
const loading = ref(false);
const loadFailed = ref(false);
const saving = ref(false);
const redirectOriginsError = ref('');
const initialValue = ref('');
const form = reactive<DomainSettingForm>(emptyForm());
const titleKey = computed(
  () =>
    ({
      'compute-wallet': 'page.computeWallet.settingTitle',
      payment: 'page.finance.paymentSetting.title',
      'referral-level': 'page.finance.referralLevelSetting.title',
      withdrawal: 'page.finance.withdrawalSetting.title',
      work: 'page.finance.workSetting.title',
    })[props.kind],
);
const updateAccessCode = computed(
  () =>
    ({
      'compute-wallet': 'setting:compute-wallet:update',
      payment: 'setting:payment:update',
      'referral-level': 'setting:referral-level:update',
      withdrawal: 'setting:withdrawal:update',
      work: 'setting:work:update',
    })[props.kind],
);
const dirty = computed(() => serialize() !== initialValue.value);
const weekdayOptions = computed(() =>
  SettingApi.Weekdays.map((value) => ({
    label: $t(weekdayMessageKeys[value]),
    value,
  })),
);
const timeZoneOptions = getTimeZoneOptions();

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    Object.assign(form, emptyForm());
    if (props.kind === 'compute-wallet') {
      Object.assign(form, await getComputeWalletSetting());
    } else if (props.kind === 'payment') {
      const setting = await getPaymentSetting();
      form.redirectOrigins = setting.redirectOrigins
        ? setting.redirectOrigins.split(',').join('\n')
        : '';
    } else if (props.kind === 'withdrawal') {
      Object.assign(form, await getWithdrawalSetting());
    } else if (props.kind === 'work') {
      Object.assign(form, await getWorkSetting());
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
  let withdrawalMinAmount = '';
  let withdrawalMaxAmount = '';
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
  if (
    props.kind === 'withdrawal' &&
    form.submissionWindowEnabled &&
    (form.submissionWeekdays.length === 0 ||
      !form.submissionStart ||
      !form.submissionEnd ||
      form.submissionStart >= form.submissionEnd)
  ) {
    ElMessage.error($t('page.finance.validation.submissionWindowInvalid'));
    return;
  }
  if (props.kind === 'withdrawal') {
    if (
      !/^[1-9][0-9]*$/.test(form.dailyLimit) ||
      Number(form.dailyLimit) > 2_147_483_647
    ) {
      ElMessage.error($t('page.finance.validation.dailyLimit'));
      return;
    }
    const minAmount = canonicalizePositiveIntegerAmount(form.minAmount);
    const maxAmount = canonicalizePositiveIntegerAmount(form.maxAmount);
    if (minAmount === undefined || maxAmount === undefined) {
      ElMessage.error($t('page.finance.validation.positiveIntegerAmount'));
      return;
    }
    withdrawalMinAmount = minAmount;
    withdrawalMaxAmount = maxAmount;
  }
  saving.value = true;
  try {
    if (props.kind === 'compute-wallet') {
      await updateComputeWalletSetting({
        dailyEarningRate: form.dailyEarningRate,
      });
    } else if (props.kind === 'payment') {
      await updatePaymentSetting({
        redirectOrigins,
      });
    } else if (props.kind === 'withdrawal') {
      await updateWithdrawalSetting({
        dailyLimit: form.dailyLimit,
        feeRate: form.feeRate,
        maxAmount: withdrawalMaxAmount,
        minAmount: withdrawalMinAmount,
        submissionEnd: form.submissionEnd,
        submissionStart: form.submissionStart,
        submissionTimeZone: form.submissionTimeZone,
        submissionWeekdays: form.submissionWeekdays,
        submissionWindowEnabled: form.submissionWindowEnabled,
      });
    } else if (props.kind === 'work') {
      await updateWorkSetting({
        allowedWeekdays: form.allowedWeekdays,
        timeZone: form.timeZone,
      });
    } else {
      await updateReferralLevelSetting({
        level1Rate: form.level1Rate,
        level2Rate: form.level2Rate,
        level3Rate: form.level3Rate,
      });
    }
    if (props.kind === 'withdrawal') {
      form.minAmount = withdrawalMinAmount;
      form.maxAmount = withdrawalMaxAmount;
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

function emptyForm(): DomainSettingForm {
  return {
    allowedWeekdays: [],
    dailyEarningRate: '0.00',
    dailyLimit: '1',
    feeRate: '0.00',
    level1Rate: '0.00',
    level2Rate: '0.00',
    level3Rate: '0.00',
    maxAmount: '0',
    minAmount: '0',
    redirectOrigins: '',
    submissionEnd: '12:00',
    submissionStart: '09:00',
    submissionTimeZone: 'Africa/Lagos',
    submissionWeekdays: [],
    submissionWindowEnabled: true,
    timeZone: 'Africa/Lagos',
  };
}

function getTimeZoneOptions() {
  const supportedValuesOf = Reflect.get(Intl, 'supportedValuesOf') as
    | ((key: string) => string[])
    | undefined;
  const values = supportedValuesOf?.('timeZone') ?? ['Africa/Lagos'];
  return values.map((value) => ({ label: value, value }));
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
    <section class="setting-page">
      <header class="setting-page__header">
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
        class="setting-page__form"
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

        <ElFormItem
          v-else-if="kind === 'compute-wallet'"
          :label="$t('page.computeWallet.rate')"
        >
          <ElInput
            v-model="form.dailyEarningRate"
            inputmode="decimal"
            :placeholder="$t('page.computeWallet.rateHint')"
          >
            <template #append>%</template>
          </ElInput>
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
          <ElFormItem :label="$t('page.finance.fields.dailyLimit')">
            <ElInput
              v-model="form.dailyLimit"
              :min="1"
              :max="2_147_483_647"
              inputmode="numeric"
              step="1"
              type="number"
            />
          </ElFormItem>
          <ElFormItem
            :label="$t('page.finance.fields.submissionWindowEnabled')"
          >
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
        </template>

        <template v-else-if="kind === 'work'">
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

        <div class="setting-page__actions">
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

<style scoped src="./setting-page-layout.css"></style>
