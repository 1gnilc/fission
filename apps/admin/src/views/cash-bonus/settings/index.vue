<script setup lang="ts">
import type { SettingsDraft } from './data';

import type { CashBonusApi } from '#/api';

import { computed, onMounted, ref, shallowRef } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { useAccess } from '@vben/access';
import { Page } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElSkeleton,
  ElSwitch,
} from 'element-plus';

import {
  estimateCashBonus,
  getCashBonusSettings,
  updateCashBonusSettings,
} from '#/api';
import { $t } from '#/locales';

import {
  cashBonusAccess,
  formatCashBonusAmount,
  formatCashBonusCount,
} from '../presentation';
import {
  formatCashBonusSettingName,
  formatCashBonusSettingValue,
  settingDefinitions,
  toSettingsDraft,
  useCashBonusReferralTierOptions,
  useCashBonusVipOptions,
  validateSettings,
} from './data';

defineOptions({ name: 'CashBonusSettings' });

const groups = [
  { name: 'reward', fields: ['enabled', 'rewardAmount'] },
  { name: 'member', fields: ['requiredVipLevel'] },
  { name: 'invitation', fields: ['inviteVipLevel', 'inviteCount'] },
  {
    name: 'final',
    fields: ['requiredReferralTier', 'finalVipLevel', 'finalInviteCount'],
  },
] as const;

const { hasAccessByCodes } = useAccess();
const canSave = computed(() =>
  hasAccessByCodes([cashBonusAccess.updateSettings]),
);
const canEstimate = computed(() =>
  hasAccessByCodes([cashBonusAccess.estimate]),
);
const vipOptions = computed(useCashBonusVipOptions);
const tierOptions = computed(useCashBonusReferralTierOptions);
const saved = shallowRef<CashBonusApi.Settings>();
const draft = ref<SettingsDraft>();
const pendingSave = shallowRef<CashBonusApi.Settings>();
const estimate = shallowRef<{
  result: CashBonusApi.Estimate;
  settings: CashBonusApi.Settings;
}>();
const loading = ref(true);
const loadFailed = ref(false);
const saving = ref(false);
const saveFailed = ref(false);
const estimating = ref(false);
const estimateFailed = ref(false);
const showErrors = ref(false);

const validation = computed(() => draft.value && validateSettings(draft.value));
const errors = computed(() =>
  showErrors.value ? validation.value?.errors : undefined,
);
const dirty = computed(
  () => !!saved.value && !isEqual(draft.value, toSettingsDraft(saved.value)),
);
const currentEstimate = computed(() =>
  isEqual(estimate.value?.settings, validation.value?.settings)
    ? estimate.value
    : undefined,
);
const disabling = computed(
  () => saved.value?.enabled && pendingSave.value?.enabled === false,
);
const changes = computed(() => {
  const previous = saved.value;
  const pending = pendingSave.value;
  if (!previous || !pending) return [];
  return settingDefinitions.flatMap(({ field }) => {
    const oldValue = previous[field];
    const newValue = pending[field];
    return oldValue === newValue
      ? []
      : [
          {
            field,
            oldValue: formatCashBonusSettingValue(field, String(oldValue)),
            newValue: formatCashBonusSettingValue(field, String(newValue)),
          },
        ];
  });
});

function setSaved(settings: CashBonusApi.Settings) {
  const nextDraft = toSettingsDraft(settings);
  saved.value = { ...settings, rewardAmount: nextDraft.rewardAmount };
  draft.value = nextDraft;
  estimate.value = undefined;
  estimateFailed.value = false;
  showErrors.value = false;
}

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    setSaved(await getCashBonusSettings());
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

function discardChanges() {
  if (saved.value) setSaved(saved.value);
}

function reviewChanges() {
  if (!canSave.value || !dirty.value || saving.value || estimating.value)
    return;
  showErrors.value = true;
  const settings = validation.value?.settings;
  if (!settings) return;
  if (isEqual(saved.value, settings)) {
    draft.value = toSettingsDraft(settings);
    return;
  }
  pendingSave.value = settings;
  saveFailed.value = false;
}

function cancelSave() {
  if (!saving.value) pendingSave.value = undefined;
}

async function save() {
  const settings = pendingSave.value;
  if (!settings || saving.value || !canSave.value) return;
  saving.value = true;
  saveFailed.value = false;
  try {
    await updateCashBonusSettings(settings);
    setSaved(settings);
    pendingSave.value = undefined;
    ElMessage.success($t('cash-bonus.settings.saved'));
  } catch {
    saveFailed.value = true;
  } finally {
    saving.value = false;
  }
}

async function runEstimate() {
  if (!canEstimate.value || estimating.value || saving.value) return;
  showErrors.value = true;
  const settings = validation.value?.settings;
  if (!settings) return;
  estimating.value = true;
  estimate.value = undefined;
  estimateFailed.value = false;
  try {
    estimate.value = { result: await estimateCashBonus(settings), settings };
  } catch {
    estimateFailed.value = true;
  } finally {
    estimating.value = false;
  }
}

onBeforeRouteLeave(async () => {
  if (!canSave.value || !dirty.value) return true;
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

onMounted(load);
</script>

<template>
  <Page>
    <ElAlert
      v-if="loadFailed"
      :title="$t('cash-bonus.settings.loadFailed')"
      type="error"
      :closable="false"
      show-icon
    >
      <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
    </ElAlert>
    <ElSkeleton v-else-if="loading" animated :rows="8" />
    <div v-else-if="draft" class="cash-bonus-settings">
      <section
        class="cash-bonus-settings__card"
        aria-labelledby="cash-bonus-settings-title"
      >
        <h1 id="cash-bonus-settings-title" class="cash-bonus-settings__title">
          {{ $t('cash-bonus.settings.title') }}
        </h1>
        <ElForm
          :model="draft"
          :disabled="saving || estimating || !(canSave || canEstimate)"
          label-position="top"
          @submit.prevent="reviewChanges"
        >
          <fieldset
            v-for="group in groups"
            :key="group.name"
            class="cash-bonus-settings__group"
          >
            <legend class="cash-bonus-settings__legend">
              {{ $t(`cash-bonus.settings.groups.${group.name}`) }}
            </legend>
            <div class="cash-bonus-settings__fields">
              <ElFormItem
                v-for="field in group.fields"
                :key="field"
                :label="formatCashBonusSettingName(field)"
                :error="errors?.[field]"
                :prop="field"
              >
                <ElSwitch
                  v-if="field === 'enabled'"
                  v-model="draft.enabled"
                  :aria-label="formatCashBonusSettingName(field)"
                  :active-text="$t('cash-bonus.settings.enabled')"
                  :inactive-text="$t('cash-bonus.settings.disabled')"
                />
                <ElInput
                  v-else-if="field === 'rewardAmount'"
                  v-model="draft.rewardAmount"
                  inputmode="decimal"
                >
                  <template #prepend>₦</template>
                </ElInput>
                <ElInput
                  v-else-if="
                    field === 'inviteCount' || field === 'finalInviteCount'
                  "
                  v-model="draft[field]"
                  inputmode="numeric"
                />
                <ElSelect
                  v-else-if="field === 'requiredReferralTier'"
                  v-model="draft.requiredReferralTier"
                >
                  <ElOption
                    v-for="option in tierOptions"
                    :key="option.value"
                    v-bind="option"
                  />
                </ElSelect>
                <ElSelect v-else v-model="draft[field]">
                  <ElOption
                    v-for="option in vipOptions"
                    :key="option.value"
                    v-bind="option"
                  />
                </ElSelect>
              </ElFormItem>
            </div>
          </fieldset>
          <div
            v-if="canSave || canEstimate"
            class="cash-bonus-settings__actions"
          >
            <ElButton
              :disabled="!dirty || estimating || saving"
              @click="discardChanges"
            >
              {{ $t('cash-bonus.settings.discard') }}
            </ElButton>
            <ElButton
              v-if="canSave"
              type="primary"
              native-type="submit"
              :disabled="!dirty || estimating"
              :loading="saving"
            >
              {{ $t('cash-bonus.settings.save') }}
            </ElButton>
          </div>
        </ElForm>
      </section>

      <div class="cash-bonus-settings__aside">
        <section
          v-if="canEstimate"
          class="cash-bonus-settings__card"
          aria-labelledby="cash-bonus-estimate-title"
        >
          <h2 id="cash-bonus-estimate-title" class="cash-bonus-settings__title">
            {{ $t('cash-bonus.estimate.title') }}
          </h2>
          <p class="cash-bonus-settings__hint">
            {{ $t('cash-bonus.estimate.hint') }}
          </p>
          <ElAlert
            v-if="estimateFailed"
            class="mb-3"
            :title="$t('cash-bonus.estimate.failed')"
            type="error"
            :closable="false"
            show-icon
          />
          <div
            v-if="currentEstimate"
            class="cash-bonus-settings__estimate"
            aria-live="polite"
          >
            <strong class="cash-bonus-settings__total">{{
              formatCashBonusAmount(currentEstimate.result.estimatedAmount)
            }}</strong>
            <dl class="cash-bonus-settings__estimate-details">
              <dt>{{ $t('cash-bonus.estimate.eligible') }}</dt>
              <dd>
                {{
                  formatCashBonusCount(
                    currentEstimate.result.eligibleCustomerCount,
                  )
                }}
              </dd>
              <dt>{{ formatCashBonusSettingName('rewardAmount') }}</dt>
              <dd>
                {{
                  formatCashBonusAmount(currentEstimate.settings.rewardAmount)
                }}
              </dd>
            </dl>
          </div>
          <ElButton
            type="primary"
            plain
            :loading="estimating"
            :disabled="saving"
            @click="runEstimate"
          >
            {{
              $t(
                currentEstimate || estimateFailed
                  ? 'cash-bonus.estimate.recalculate'
                  : 'cash-bonus.estimate.run',
              )
            }}
          </ElButton>
        </section>
        <section
          class="cash-bonus-settings__card"
          aria-labelledby="cash-bonus-effect-title"
        >
          <h2 id="cash-bonus-effect-title" class="cash-bonus-settings__title">
            {{ $t('cash-bonus.settings.effectTitle') }}
          </h2>
          <p class="cash-bonus-settings__hint">
            {{ $t('cash-bonus.settings.impact') }}
          </p>
          <p class="cash-bonus-settings__hint">
            {{ $t('cash-bonus.settings.availability') }}
          </p>
        </section>
      </div>
    </div>

    <ElDialog
      :model-value="!!pendingSave"
      :title="
        $t(
          disabling
            ? 'cash-bonus.settings.closeTitle'
            : 'cash-bonus.settings.confirmTitle',
        )
      "
      :close-on-click-modal="!saving"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      width="min(42rem, calc(100vw - 2rem))"
      @update:model-value="cancelSave"
    >
      <p class="cash-bonus-settings__hint">
        {{ $t('cash-bonus.settings.impact') }}
      </p>
      <p v-if="disabling" class="cash-bonus-settings__hint">
        {{ $t('cash-bonus.settings.closing') }}
      </p>
      <ElAlert
        v-if="saveFailed"
        class="mb-3"
        :title="$t('cash-bonus.settings.saveFailed')"
        type="error"
        :closable="false"
        show-icon
      />
      <table class="cash-bonus-settings__changes">
        <thead>
          <tr>
            <th scope="col">{{ $t('page.settingLog.table.name') }}</th>
            <th scope="col">{{ $t('page.settingLog.table.oldValue') }}</th>
            <th scope="col">{{ $t('page.settingLog.table.newValue') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="change in changes" :key="change.field">
            <th scope="row">{{ formatCashBonusSettingName(change.field) }}</th>
            <td>{{ change.oldValue }}</td>
            <td>{{ change.newValue }}</td>
          </tr>
        </tbody>
      </table>
      <template #footer>
        <ElButton :disabled="saving" @click="cancelSave">
          {{ $t('common.cancel') }}
        </ElButton>
        <ElButton type="primary" :loading="saving" @click="save">
          {{
            $t(
              disabling
                ? 'cash-bonus.settings.confirmClose'
                : 'cash-bonus.settings.confirmSave',
            )
          }}
        </ElButton>
      </template>
    </ElDialog>
  </Page>
</template>

<style scoped>
.cash-bonus-settings {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(17rem, 1fr);
  gap: 1rem;
  align-items: start;
}

.cash-bonus-settings__card {
  min-width: 0;
  padding: 1.25rem;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-light);
  border-radius: 0.5rem;
}

.cash-bonus-settings__title {
  margin: 0 0 1rem;
  font-size: 1rem;
  font-weight: 600;
}

.cash-bonus-settings__group {
  min-width: 0;
  padding-top: 0.75rem;
  border-top: 1px solid var(--el-border-color-light);
}

.cash-bonus-settings__legend {
  padding-right: 0.75rem;
  font-size: 0.875rem;
  font-weight: 600;
}

.cash-bonus-settings__fields {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 11rem), 1fr));
  gap: 0 1rem;
}

.cash-bonus-settings__fields :deep(.el-form-item__label) {
  height: auto;
  line-height: 1.45;
}

.cash-bonus-settings__fields :deep(.el-form-item__error) {
  position: static;
  line-height: 1.35;
}

.cash-bonus-settings__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  justify-content: flex-end;
  padding-top: 0.75rem;
  border-top: 1px solid var(--el-border-color-light);
}

.cash-bonus-settings__aside {
  display: grid;
  gap: 1rem;
}

.cash-bonus-settings__hint {
  margin-bottom: 0.75rem;
  line-height: 1.55;
  color: var(--el-text-color-secondary);
}

.cash-bonus-settings__estimate {
  padding: 0.75rem;
  margin-bottom: 0.75rem;
  background: var(--el-color-primary-light-9);
  border-radius: 0.375rem;
}

.cash-bonus-settings__total {
  display: block;
  font-size: 1.4rem;
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}

.cash-bonus-settings__estimate-details {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr);
  gap: 0.625rem;
  margin-top: 0.5rem;
  font-size: 0.875rem;
}

.cash-bonus-settings__estimate-details dd {
  margin: 0;
  font-variant-numeric: tabular-nums;
  text-align: end;
  overflow-wrap: anywhere;
}

.cash-bonus-settings__changes {
  width: 100%;
  border-collapse: collapse;
}

.cash-bonus-settings__changes :is(th, td) {
  padding: 0.5rem;
  text-align: start;
  overflow-wrap: anywhere;
  border-bottom: 1px solid var(--el-border-color-light);
}

@media (max-width: 950px) {
  .cash-bonus-settings {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
