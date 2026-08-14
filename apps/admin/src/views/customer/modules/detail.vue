<script setup lang="ts">
import type { CustomerApi } from '#/api';

import { ref } from 'vue';

import { useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElMessage,
  ElMessageBox,
  ElTag,
} from 'element-plus';

import {
  enableCustomerAutomaticTier,
  getCustomerInfo,
  updateCustomerReferralTier,
} from '#/api';
import { $t } from '#/locales';

const customerId = ref('');
const detail = ref<CustomerApi.Detail>();
const loading = ref(false);
const failed = ref(false);
const tierUpdating = ref(false);

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(open) {
    if (!open) {
      detail.value = undefined;
      return;
    }
    customerId.value = String(
      drawerApi.getData<{ customerId: string }>().customerId,
    );
    drawerApi.setState({ title: $t('page.customer.drawer.detailTitle') });
    await load();
  },
});

async function load() {
  loading.value = true;
  failed.value = false;
  try {
    detail.value = await getCustomerInfo(customerId.value);
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}

function display(value: null | number | string | undefined) {
  return value === null || value === undefined || value === '' ? '-' : value;
}

function formatNetwork(
  ip: string | undefined,
  countryCode: string | undefined,
  region: string | undefined,
  city: string | undefined,
) {
  return [ip, countryCode, region, city].filter(Boolean).join(' · ') || '-';
}

const referralTierMessageKeys: Record<CustomerApi.ReferralTier, string> = {
  DIAMOND: 'page.customer.detail.referralTiers.diamond',
  GOLD: 'page.customer.detail.referralTiers.gold',
  PLATINUM: 'page.customer.detail.referralTiers.platinum',
  REGULAR: 'page.customer.detail.referralTiers.regular',
};

function formatReferralTier(tier: CustomerApi.ReferralTier | undefined) {
  return tier ? $t(referralTierMessageKeys[tier]) : '-';
}

async function updateReferralTier() {
  const customer = detail.value;
  if (!customer) return;
  let value: string;
  try {
    const result = await ElMessageBox.prompt(
      $t('page.customer.messages.referralTierPrompt'),
      $t('page.customer.actions.updateReferralTier'),
      {
        inputPlaceholder: $t('page.customer.messages.referralTierInvalid'),
        inputValidator: (input) =>
          /^(?:REGULAR|GOLD|PLATINUM|DIAMOND)$/u.test(
            input.trim().toUpperCase(),
          )
            ? true
            : $t('page.customer.messages.referralTierInvalid'),
        type: 'warning',
      },
    );
    value = result.value.trim().toUpperCase();
  } catch {
    return;
  }
  if (!isCustomerReferralTier(value)) return;

  tierUpdating.value = true;
  try {
    await updateCustomerReferralTier(customer.id, value);
    ElMessage.success($t('page.customer.messages.referralTierSuccess'));
    await load();
  } finally {
    tierUpdating.value = false;
  }
}

async function enableAutomaticTier() {
  const customer = detail.value;
  if (!customer) return;
  try {
    await ElMessageBox.confirm(
      $t('page.customer.messages.automaticTierConfirm', {
        name: customer.nickname,
      }),
      $t('page.customer.actions.enableAutomaticTier'),
      { type: 'warning' },
    );
  } catch {
    return;
  }

  tierUpdating.value = true;
  try {
    await enableCustomerAutomaticTier(customer.id);
    ElMessage.success($t('page.customer.messages.automaticTierSuccess'));
    await load();
  } finally {
    tierUpdating.value = false;
  }
}

function isCustomerReferralTier(
  value: string,
): value is CustomerApi.ReferralTier {
  return (
    value === 'REGULAR' ||
    value === 'GOLD' ||
    value === 'PLATINUM' ||
    value === 'DIAMOND'
  );
}
</script>

<template>
  <Drawer class="w-full sm:max-w-3xl">
    <ElAlert
      v-if="failed"
      :title="$t('page.customer.messages.detailFailed')"
      type="error"
      show-icon
    >
      <template #default>
        <VbenButton size="sm" variant="outline" @click="load">
          <IconifyIcon icon="lucide:refresh-cw" class="mr-2 size-4" />
          {{ $t('page.customer.actions.retry') }}
        </VbenButton>
      </template>
    </ElAlert>

    <div v-else v-loading="loading" class="customer-detail min-h-40">
      <template v-if="detail">
        <section class="customer-detail__section">
          <h3 class="customer-detail__section-title">
            {{ $t('page.customer.detail.sections.identity') }}
          </h3>
          <ElDescriptions :column="2" border>
            <ElDescriptionsItem :label="$t('page.customer.detail.phone')">
              +{{ detail.dialCode }} {{ detail.phone }}
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.customer.detail.nickname')">
              {{ detail.nickname }}
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.customer.detail.email')">
              {{ display(detail.email) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.customer.detail.created')">
              {{ formatDateTime(detail.createTime) }}
            </ElDescriptionsItem>
          </ElDescriptions>
        </section>

        <section class="customer-detail__section">
          <h3 class="customer-detail__section-title">
            {{ $t('page.customer.detail.sections.account') }}
          </h3>
          <ElDescriptions :column="2" border>
            <ElDescriptionsItem :label="$t('page.customer.detail.status')">
              <ElTag :type="detail.status ? 'success' : 'info'" effect="plain">
                {{
                  detail.status
                    ? $t('page.rbacCommon.enabled')
                    : $t('page.rbacCommon.disabled')
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.customer.detail.online')">
              <ElTag :type="detail.online ? 'success' : 'info'" effect="plain">
                {{
                  detail.online
                    ? $t('page.customer.detail.onlineValue')
                    : $t('page.customer.detail.offlineValue')
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.paymentPassword')"
            >
              <ElTag
                :type="detail.paymentPasswordSet ? 'success' : 'info'"
                effect="plain"
              >
                {{
                  detail.paymentPasswordSet
                    ? $t('page.customer.detail.paymentPasswordSet')
                    : $t('page.customer.detail.paymentPasswordUnset')
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.customer.detail.balance')">
              <span class="tabular-nums">
                {{ detail.currency }} {{ display(detail.balance) }}
              </span>
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.depositTotal')"
            >
              <span class="tabular-nums">
                {{ detail.currency }} {{ display(detail.depositTotal) }}
              </span>
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.withdrawTotal')"
            >
              <span class="tabular-nums">
                {{ detail.currency }} {{ display(detail.withdrawTotal) }}
              </span>
            </ElDescriptionsItem>
          </ElDescriptions>
        </section>

        <section class="customer-detail__section">
          <h3 class="customer-detail__section-title">
            {{ $t('page.customer.detail.sections.referral') }}
          </h3>
          <ElDescriptions :column="2" border>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.invitationCode')"
            >
              {{ display(detail.invitationCode) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.referralTier')"
            >
              {{ formatReferralTier(detail.referralTier) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.qualifiedCount')"
            >
              {{ display(detail.qualifiedCount) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.automaticTier')"
            >
              {{
                detail.autoTier
                  ? $t('page.rbacCommon.enabled')
                  : $t('page.rbacCommon.disabled')
              }}
            </ElDescriptionsItem>
          </ElDescriptions>
          <div class="customer-detail__referral-actions">
            <ElButton
              v-access:code="'customer:referral-tier:update'"
              :loading="tierUpdating"
              @click="updateReferralTier"
            >
              {{ $t('page.customer.actions.updateReferralTier') }}
            </ElButton>
            <ElButton
              v-access:code="'customer:referral-tier:automatic'"
              :disabled="Boolean(detail.autoTier)"
              :loading="tierUpdating"
              type="primary"
              @click="enableAutomaticTier"
            >
              {{ $t('page.customer.actions.enableAutomaticTier') }}
            </ElButton>
          </div>
        </section>

        <section class="customer-detail__section">
          <h3 class="customer-detail__section-title">
            {{ $t('page.customer.detail.sections.network') }}
          </h3>
          <ElDescriptions :column="1" border>
            <ElDescriptionsItem :label="$t('page.customer.detail.regNetwork')">
              {{
                formatNetwork(
                  detail.regIp,
                  detail.regCountryCode,
                  detail.regRegion,
                  detail.regCity,
                )
              }}
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.customer.detail.activeNetwork')"
            >
              {{
                formatNetwork(
                  detail.activeIp,
                  detail.activeCountryCode,
                  detail.activeRegion,
                  detail.activeCity,
                )
              }}
            </ElDescriptionsItem>
          </ElDescriptions>
        </section>
      </template>
    </div>
  </Drawer>
</template>

<style scoped>
.customer-detail {
  padding-bottom: 1rem;
}

.customer-detail__section {
  margin-bottom: 1.5rem;
}

.customer-detail__section:last-child {
  margin-bottom: 0;
}

.customer-detail__section-title {
  margin: 0 0 0.75rem;
  font-size: 0.9375rem;
  font-weight: 600;
}

.customer-detail__referral-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem;
  margin-top: 1rem;
}
</style>
