<script setup lang="ts">
import type { ComputeWalletEarningTier } from '#/api';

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
  ElMessageBox,
} from 'element-plus';

import { getComputeWalletSetting, updateComputeWalletSetting } from '#/api';
import { $t } from '#/locales';
import { canonicalizeAmount } from '#/utils/amount';
type EditableTier = ComputeWalletEarningTier & { key: number };
const form = reactive<{ earningTiers: EditableTier[] }>({ earningTiers: [] });
const loading = ref(true);
const loadFailed = ref(false);
const saving = ref(false);
const initialValue = ref('');
let nextTierKey = 0;
const updateAccessCode = 'compute-wallet:setting:update';
const dirty = computed(() => JSON.stringify(form) !== initialValue.value);
async function load() {
  loading.value = true;
  loadFailed.value = false;
  try {
    const setting = await getComputeWalletSetting();
    form.earningTiers = setting.earningTiers.map((tier) => ({
      ...tier,
      key: nextTierKey++,
    }));
    initialValue.value = JSON.stringify(form);
  } catch {
    loadFailed.value = true;
  } finally {
    loading.value = false;
  }
}
async function save() {
  if (loading.value || saving.value || !dirty.value) return;
  const earningTiers: EditableTier[] = [];
  const thresholds = new Set<string>();
  for (const tier of form.earningTiers) {
    const minimumBalance = canonicalizeAmount(tier.minimumBalance);
    const dailyEarningRate = canonicalizeAmount(tier.dailyEarningRate);
    // Canonical percentages retain two fractional digits, so 100.00 has six characters.
    if (
      minimumBalance === undefined ||
      dailyEarningRate === undefined ||
      dailyEarningRate.length > 5 ||
      thresholds.has(minimumBalance)
    ) {
      ElMessage.error($t('page.computeWallet.tierInvalid'));
      return;
    }
    thresholds.add(minimumBalance);
    earningTiers.push({ ...tier, minimumBalance, dailyEarningRate });
  }
  earningTiers.sort((left, right) => {
    // Canonical amounts have the same fractional scale; compare strings without losing precision.
    const lengthDifference =
      left.minimumBalance.length - right.minimumBalance.length;
    if (lengthDifference !== 0) return lengthDifference;
    if (left.minimumBalance < right.minimumBalance) return -1;
    if (left.minimumBalance > right.minimumBalance) return 1;
    return 0;
  });
  saving.value = true;
  try {
    await updateComputeWalletSetting({
      earningTiers: earningTiers.map(
        ({ minimumBalance, dailyEarningRate }) => ({
          minimumBalance,
          dailyEarningRate,
        }),
      ),
    });
    form.earningTiers = earningTiers;
    initialValue.value = JSON.stringify(form);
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
    <section class="compute-wallet-setting">
      <header class="compute-wallet-setting__header">
        <h1>{{ $t('page.computeWallet.settingTitle') }}</h1>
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
        class="compute-wallet-setting__form"
        label-position="top"
        :model="form"
      >
        <p class="compute-wallet-setting__hint">
          {{ $t('page.computeWallet.tiersHint') }}
        </p>
        <p
          v-if="form.earningTiers.length === 0"
          class="compute-wallet-setting__empty"
        >
          {{ $t('page.computeWallet.emptyTiers') }}
        </p>
        <div
          v-for="tier in form.earningTiers"
          :key="tier.key"
          class="compute-wallet-setting__tier"
        >
          <ElFormItem :label="$t('page.computeWallet.minimumBalance')">
            <ElInput
              v-model="tier.minimumBalance"
              inputmode="decimal"
              :disabled="loading || saving"
            >
              <template #prepend>₦</template>
            </ElInput>
          </ElFormItem>
          <ElFormItem :label="$t('page.computeWallet.rate')">
            <ElInput
              v-model="tier.dailyEarningRate"
              inputmode="decimal"
              :placeholder="$t('page.computeWallet.rateHint')"
              :disabled="loading || saving"
            >
              <template #append>%</template>
            </ElInput>
          </ElFormItem>
          <ElButton
            v-access:code="updateAccessCode"
            class="compute-wallet-setting__remove"
            type="danger"
            plain
            :disabled="loading || saving"
            @click="
              form.earningTiers = form.earningTiers.filter(
                (item) => item.key !== tier.key,
              )
            "
          >
            {{ $t('page.computeWallet.removeTier') }}
          </ElButton>
        </div>
        <ElButton
          v-access:code="updateAccessCode"
          :disabled="loading || saving"
          @click="
            form.earningTiers.push({
              key: nextTierKey++,
              minimumBalance: '',
              dailyEarningRate: '',
            })
          "
        >
          {{ $t('page.computeWallet.addTier') }}
        </ElButton>
        <div class="compute-wallet-setting__actions">
          <ElButton
            v-access:code="updateAccessCode"
            type="primary"
            :disabled="loading || !dirty"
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
.compute-wallet-setting {
  display: grid;
  gap: 1rem;
  max-width: 48rem;
  padding: 1.5rem;
}

.compute-wallet-setting__hint {
  margin: 0;
  line-height: 1.7;
  color: var(--el-text-color-secondary);
}

.compute-wallet-setting__empty {
  padding: 1.25rem;
  color: var(--el-text-color-secondary);
  border: 1px dashed var(--el-border-color);
  border-radius: 8px;
}

.compute-wallet-setting__tier {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(0, 1fr) auto;
  gap: 0.75rem;
  align-items: end;
}

.compute-wallet-setting__tier :deep(.el-form-item) {
  margin-bottom: 0;
}

.compute-wallet-setting__tier :deep(.el-form-item__label) {
  height: auto;
  padding-bottom: 4px;
  font-size: 13px;
  line-height: 1.4;
}

.compute-wallet-setting__remove {
  margin-top: 0;
}

@media (max-width: 600px) {
  .compute-wallet-setting__tier {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    gap: 0.5rem;
  }

  .compute-wallet-setting__tier :deep(.el-form-item) {
    margin-bottom: 0;
  }

  .compute-wallet-setting__tier :deep(.el-form-item__label) {
    height: auto;
    padding-bottom: 4px;
    font-size: 13px;
    line-height: 1.4;
  }

  .compute-wallet-setting__remove {
    grid-column: 1 / -1;
    justify-self: end;
    margin: 0;
  }
}

.compute-wallet-setting__header h1 {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.compute-wallet-setting__form {
  display: grid;
  gap: 0.625rem;
  max-width: 36rem;
}

.compute-wallet-setting__actions {
  display: flex;
  justify-content: flex-end;
}
</style>
