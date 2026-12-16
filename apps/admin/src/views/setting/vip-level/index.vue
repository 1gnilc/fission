<script setup lang="ts">
import type { SettingApi } from '#/api';

import { computed, onMounted, reactive, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { useAccess } from '@vben/access';
import { Page } from '@vben/common-ui';

import {
  ElButton,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
} from 'element-plus';

import { getVipLevelSetting, updateVipLevelSetting } from '#/api';
import { $t } from '#/locales';
import { formatVipLevel, VIP_LEVELS } from '#/utils/vip';

defineOptions({ name: 'VipLevelSetting' });

const UPDATE_ACCESS_CODE = 'setting:vip-level:update';
const { hasAccessByCodes } = useAccess();
const canUpdate = computed(() => hasAccessByCodes([UPDATE_ACCESS_CODE]));

const form = reactive<SettingApi.VipLevelSetting>({ rules: [] });
const savedValue = ref(JSON.stringify(form.rules));
const dirty = computed(() => JSON.stringify(form.rules) !== savedValue.value);
const loading = ref(true);
const loadFailed = ref(false);
const saving = ref(false);
const fields = [
  {
    key: 'experienceThreshold',
    heading: 'threshold',
    label: 'thresholdForLevel',
  },
  { key: 'vipBonusRate', heading: 'bonusRate', label: 'bonusForLevel' },
] as const;
const validationError = ref<{
  field: (typeof fields)[number]['key'];
  message:
    | 'ascending'
    | 'decreasingBonus'
    | 'invalidBonus'
    | 'invalidThreshold';
  vipLevel: number;
}>();

function invalid(vipLevel: number, field: (typeof fields)[number]['key']) {
  return (
    validationError.value?.vipLevel === vipLevel &&
    validationError.value.field === field
  );
}

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const setting = await getVipLevelSetting();
    const byLevel = new Map(setting.rules.map((rule) => [rule.vipLevel, rule]));
    form.rules = VIP_LEVELS.slice(1).map(
      (vipLevel) =>
        byLevel.get(vipLevel) ?? {
          experienceThreshold: '',
          vipBonusRate: '0.00',
          vipLevel,
        },
    );
    savedValue.value = JSON.stringify(form.rules);
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function parseDecimal(value: string) {
  if (!/^\d+(?:\.\d{1,2})?$/u.test(value)) return undefined;
  const [integer = '0', fraction = ''] = value.split('.');
  const units = integer.replace(/^0+(?=\d)/u, '');
  if (units.length > 21) return;
  const formatted = `${units}.${fraction.padEnd(2, '0')}`;
  return { formatted, hundredths: BigInt(formatted.replace('.', '')) };
}

async function save() {
  if (!canUpdate.value || loading.value || saving.value || !dirty.value) return;

  const rules: SettingApi.VipLevelRule[] = [];
  let previousThreshold: bigint | undefined;
  let previousBonus: bigint | undefined;
  for (const rule of form.rules) {
    const { vipLevel } = rule;
    const threshold = parseDecimal(rule.experienceThreshold);
    if (!threshold?.hundredths) {
      validationError.value = {
        field: 'experienceThreshold',
        message: 'invalidThreshold',
        vipLevel,
      };
      return;
    }
    if (
      previousThreshold !== undefined &&
      threshold.hundredths <= previousThreshold
    ) {
      validationError.value = {
        field: 'experienceThreshold',
        message: 'ascending',
        vipLevel,
      };
      return;
    }
    const bonus = parseDecimal(rule.vipBonusRate);
    if (!bonus || bonus.hundredths > 10_000) {
      validationError.value = {
        field: 'vipBonusRate',
        message: 'invalidBonus',
        vipLevel,
      };
      return;
    }
    if (previousBonus !== undefined && bonus.hundredths < previousBonus) {
      validationError.value = {
        field: 'vipBonusRate',
        message: 'decreasingBonus',
        vipLevel,
      };
      return;
    }
    previousThreshold = threshold.hundredths;
    previousBonus = bonus.hundredths;
    rules.push({
      experienceThreshold: threshold.formatted,
      vipBonusRate: bonus.formatted,
      vipLevel,
    });
  }

  saving.value = true;
  try {
    await updateVipLevelSetting({ rules });
    form.rules = rules;
    savedValue.value = JSON.stringify(rules);
    ElMessage.success($t('page.vipLevelSetting.saved'));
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
        <h1>{{ $t('page.vipLevelSetting.title') }}</h1>
      </header>

      <div v-if="loadFailed">
        <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
      </div>

      <ElForm
        v-else
        v-loading="loading"
        :model="form"
        class="setting-page__form vip-level-setting__form"
        @submit.prevent="save"
      >
        <table class="vip-level-setting__rules">
          <thead>
            <tr>
              <th scope="col">{{ $t('page.vip.level') }}</th>
              <th v-for="field in fields" :key="field.key" scope="col">
                {{ $t(`page.vipLevelSetting.${field.heading}`) }}
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="rule in form.rules" :key="rule.vipLevel">
              <th scope="row">{{ formatVipLevel(rule.vipLevel) }}</th>
              <td v-for="field in fields" :key="field.key">
                <ElFormItem
                  :error="
                    validationError && invalid(rule.vipLevel, field.key)
                      ? $t(`page.vipLevelSetting.${validationError.message}`)
                      : ''
                  "
                  class="vip-level-setting__input"
                >
                  <ElInput
                    v-model="rule[field.key]"
                    :aria-invalid="invalid(rule.vipLevel, field.key)"
                    :aria-label="
                      $t(`page.vipLevelSetting.${field.label}`, {
                        level: formatVipLevel(rule.vipLevel),
                      })
                    "
                    :aria-required="canUpdate"
                    :disabled="saving"
                    :readonly="!canUpdate"
                    inputmode="decimal"
                    @input="validationError = undefined"
                  />
                </ElFormItem>
              </td>
            </tr>
          </tbody>
        </table>
        <ul class="vip-level-setting__notes">
          <li>{{ $t('page.vipLevelSetting.levelHelp') }}</li>
          <li>{{ $t('page.vipLevelSetting.bonusHelp') }}</li>
          <li>{{ $t('page.vipLevelSetting.decreasingBonus') }}</li>
          <li>{{ $t('page.vipLevelSetting.effectiveHelp') }}</li>
        </ul>
        <div class="setting-page__actions">
          <ElButton
            v-access:code="UPDATE_ACCESS_CODE"
            :disabled="loading || !dirty"
            :loading="saving"
            native-type="submit"
            type="primary"
          >
            {{ $t('page.rbacCommon.save') }}
          </ElButton>
        </div>
      </ElForm>
    </section>
  </Page>
</template>

<style scoped src="../components/setting-page-layout.css"></style>

<style scoped>
.vip-level-setting__form {
  max-width: 100%;
}

.vip-level-setting__notes {
  padding-inline-start: 1.25rem;
  margin: 0 0 1rem;
  font-size: 0.875rem;
  line-height: 1.75;
  color: hsl(var(--muted-foreground));
  list-style: disc;
}

.vip-level-setting__rules {
  width: 100%;
  margin-bottom: 1rem;
  border-collapse: collapse;
}

.vip-level-setting__rules th,
.vip-level-setting__rules td {
  padding: 0.5rem 0.75rem;
  text-align: start;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.vip-level-setting__rules thead {
  background-color: var(--el-fill-color-light);
}

.vip-level-setting__input {
  margin-bottom: 0;
}

.vip-level-setting__input :deep(.el-form-item__error) {
  position: static;
}
</style>
