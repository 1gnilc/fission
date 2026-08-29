<script setup lang="ts">
import type { ReferralTierRow } from './data';

import type { VxeTableGridOptions } from '#/adapter/vxe-table';

import { computed, ref } from 'vue';
import { onBeforeRouteLeave } from 'vue-router';

import { Page, VbenButton } from '@vben/common-ui';

import {
  ElAlert,
  ElButton,
  ElInputNumber,
  ElMessage,
  ElMessageBox,
} from 'element-plus';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getReferralTierRules, updateReferralTierRules } from '#/api';
import { $t } from '#/locales';

import { referralTierMessageKeys } from '../message-keys';
import { useColumns } from './data';

const rules = ref<ReferralTierRow[]>([]);
const loadFailed = ref(false);
const saving = ref(false);
const initialValue = ref('');
const managedRules = computed(() =>
  rules.value.filter((rule) => rule.tier !== 'REGULAR'),
);
const dirty = computed(
  () => JSON.stringify(rules.value) !== initialValue.value,
);

const [Grid, gridApi] = useVbenVxeGrid<ReferralTierRow>({
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    keepSource: true,
    pagerConfig: { enabled: false },
    proxyConfig: {
      ajax: {
        async query() {
          loadFailed.value = false;
          try {
            const result = await getReferralTierRules();
            const list = result.map((rule) => ({
              ...rule,
              rate: Number(rule.rate),
              threshold: Number(rule.threshold),
            }));
            rules.value = list;
            initialValue.value = JSON.stringify(list);
            return { list, total: list.length };
          } catch (error) {
            loadFailed.value = true;
            throw error;
          }
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'tier' },
    toolbarConfig: {
      custom: true,
      zoom: true,
    },
  } as VxeTableGridOptions<ReferralTierRow>,
});

async function onSave() {
  saving.value = true;
  try {
    await updateReferralTierRules(
      managedRules.value.map((rule) => ({
        ...rule,
        rate: rule.rate.toFixed(2),
      })),
    );
    initialValue.value = JSON.stringify(rules.value);
    ElMessage.success($t('page.finance.messages.saved'));
  } finally {
    saving.value = false;
  }
}

function onRetry() {
  void gridApi.query();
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
</script>

<template>
  <Page auto-content-height>
    <ElAlert
      v-if="loadFailed"
      :title="$t('page.finance.messages.loadFailed')"
      type="error"
      show-icon
    >
      <ElButton @click="onRetry">
        {{ $t('page.finance.common.retry') }}
      </ElButton>
    </ElAlert>

    <Grid :table-title="$t('page.finance.referralTier.title')">
      <template #toolbar-tools>
        <VbenButton
          v-access:code="'setting:referral-tier:update'"
          size="sm"
          :disabled="!dirty"
          :loading="saving"
          @click="onSave"
        >
          {{ $t('page.rbacCommon.save') }}
        </VbenButton>
      </template>

      <template #tier="{ row }">
        {{ $t(referralTierMessageKeys[row.tier]) }}
      </template>

      <template #threshold="{ row }">
        <ElInputNumber
          v-if="row.tier !== 'REGULAR'"
          v-model="row.threshold"
          class="w-full"
          :controls="false"
          :min="0"
          :precision="0"
          :value-on-clear="0"
        />
        <span v-else>{{ row.threshold }}</span>
      </template>

      <template #rate="{ row }">
        <ElInputNumber
          v-if="row.tier !== 'REGULAR'"
          v-model="row.rate"
          class="w-full"
          :controls="false"
          :max="100"
          :min="0"
          :precision="2"
          :value-on-clear="0"
        />
        <span v-else>{{ row.rate }}%</span>
      </template>
    </Grid>
  </Page>
</template>
