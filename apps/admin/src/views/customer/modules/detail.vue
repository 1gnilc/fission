<script setup lang="ts">
import type { CustomerApi } from '#/api';

import { computed, ref } from 'vue';

import { useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElTag,
} from 'element-plus';

import { getCustomerInfo } from '#/api';
import { $t } from '#/locales';
import {
  createVipExperienceFormatter,
  formatVipLevel,
  MAX_VIP_LEVEL,
} from '#/utils/vip';

import ReferralSummary from './referral-summary.vue';

const customerId = ref('');
const detail = ref<CustomerApi.Detail>();
const loading = ref(false);
const failed = ref(false);
const formatVipExperience = computed(createVipExperienceFormatter);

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

function formatRate(value: null | string | undefined) {
  return value ? `${value}%` : $t('page.customer.detail.useProductRate');
}

function formatNetwork(
  ip: string | undefined,
  countryCode: string | undefined,
  region: string | undefined,
  city: string | undefined,
) {
  return [ip, countryCode, region, city].filter(Boolean).join(' · ') || '-';
}
</script>

<template>
  <Drawer class="w-full sm:max-w-6xl">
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
            <ElDescriptionsItem
              :label="$t('page.customer.detail.everDeposited')"
            >
              <ElTag
                :type="detail.everDeposited ? 'warning' : 'info'"
                effect="plain"
              >
                {{
                  $t(
                    detail.everDeposited
                      ? 'page.customer.depositStatus.deposited'
                      : 'page.customer.depositStatus.notDeposited',
                  )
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
              :label="$t('page.customer.detail.realCustomer')"
            >
              <ElTag
                :type="detail.realCustomer ? 'success' : 'info'"
                effect="plain"
              >
                {{
                  detail.realCustomer
                    ? $t('page.customer.realCustomer.true')
                    : $t('page.customer.realCustomer.false')
                }}
              </ElTag>
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.customer.detail.agent')">
              <ElTag :type="detail.agent ? 'success' : 'info'" effect="plain">
                {{
                  detail.agent
                    ? $t('page.customer.agent.true')
                    : $t('page.customer.agent.false')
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
              :label="$t('page.customer.detail.dailyEarningRateOverride')"
            >
              {{ formatRate(detail.dailyEarningRateOverride) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.computeWallet.balance')">
              {{ detail.currency }}
              {{ display(detail.computeWalletBalance) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.computeWallet.earningTotal')">
              {{ detail.currency }}
              {{ display(detail.computeEarningTotal) }}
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
            <ElDescriptionsItem :label="$t('page.vip.level')">
              {{ formatVipLevel(detail.vipLevel) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem :label="$t('page.vip.experience')">
              <span class="tabular-nums">
                {{ formatVipExperience(detail.vipExperience) }}
              </span>
            </ElDescriptionsItem>
            <ElDescriptionsItem
              :label="$t('page.vip.upgradeProgress')"
              :span="2"
            >
              <template
                v-if="
                  detail.nextVipLevel !== undefined &&
                  detail.remainingExperience !== undefined
                "
              >
                {{
                  $t('page.vip.remainingExperience', {
                    experience: formatVipExperience(detail.remainingExperience),
                    level: formatVipLevel(detail.nextVipLevel),
                  })
                }}
              </template>
              <template v-else>
                {{
                  $t(
                    detail.vipLevel === MAX_VIP_LEVEL
                      ? 'page.vip.maximumLevelReached'
                      : 'page.vip.unconfigured',
                  )
                }}
              </template>
            </ElDescriptionsItem>
          </ElDescriptions>
        </section>

        <ReferralSummary :detail="detail" />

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
</style>
