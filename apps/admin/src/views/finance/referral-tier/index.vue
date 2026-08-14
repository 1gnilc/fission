<script setup lang="ts">
import type { SettingApi } from '#/api';

import { computed, onMounted, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElTable,
  ElTableColumn,
} from 'element-plus';

import { getReferralTierRules, updateReferralTierRules } from '#/api';
import { $t } from '#/locales';

const rules = ref<SettingApi.ReferralTierRule[]>([]);
const loading = ref(false);
const saving = ref(false);
const loadFailed = ref(false);
const initialValue = ref('');
const managedRules = computed(() =>
  rules.value.filter((rule) => rule.tier !== 'REGULAR'),
);
const dirty = computed(
  () => JSON.stringify(rules.value) !== initialValue.value,
);

async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    rules.value = await getReferralTierRules();
    initialValue.value = JSON.stringify(rules.value);
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}

async function save() {
  saving.value = true;
  try {
    await updateReferralTierRules(managedRules.value);
    initialValue.value = JSON.stringify(rules.value);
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

onMounted(load);
</script>

<template>
  <Page>
    <section class="referral-tier-setting">
      <header class="referral-tier-setting__header">
        <h1>{{ $t('page.finance.referralTier.title') }}</h1>
      </header>
      <ElAlert
        v-if="loadFailed"
        :title="$t('page.finance.messages.loadFailed')"
        type="error"
        show-icon
      >
        <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
      </ElAlert>
      <template v-else>
        <ElTable v-loading="loading" :data="rules" row-key="tier">
          <ElTableColumn prop="tier" :label="$t('page.finance.fields.tier')" />
          <ElTableColumn :label="$t('page.finance.fields.threshold')">
            <template #default="{ row }">
              <ElInput
                v-if="row.tier !== 'REGULAR'"
                v-model.number="row.threshold"
                inputmode="numeric"
              />
              <span v-else>{{ row.threshold }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn :label="$t('page.finance.fields.rate')">
            <template #default="{ row }">
              <ElInput
                v-if="row.tier !== 'REGULAR'"
                v-model="row.rate"
                inputmode="decimal"
              >
                <template #append>%</template>
              </ElInput>
              <span v-else>{{ row.rate }}%</span>
            </template>
          </ElTableColumn>
        </ElTable>
        <div class="referral-tier-setting__actions">
          <ElButton
            v-access:code="'setting:referral-tier:update'"
            type="primary"
            :disabled="!dirty"
            :loading="saving"
            @click="save"
          >
            {{ $t('page.rbacCommon.save') }}
          </ElButton>
        </div>
      </template>
    </section>
  </Page>
</template>

<style scoped>
.referral-tier-setting {
  display: grid;
  gap: 1rem;
  max-width: 52rem;
  padding: 1.5rem;
}

.referral-tier-setting__header h1 {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.referral-tier-setting__actions {
  display: flex;
  justify-content: flex-end;
}
</style>
