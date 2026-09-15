<script setup lang="ts">
import type { CustomerApi } from '#/api/customer';

import { ElDescriptions, ElDescriptionsItem } from 'element-plus';

import { $t } from '#/locales';

import { formatReferralTier } from '../data';

interface Props {
  detail: {
    autoTier: boolean;
    directRegistrationCount: string;
    invitationCode?: string;
    qualifiedCount: string;
    referralTier: CustomerApi.ReferralTier;
  };
}

defineProps<Props>();

function display(value: null | number | string | undefined) {
  return value === null || value === undefined || value === '' ? '-' : value;
}
</script>

<template>
  <section class="customer-referral-summary">
    <h3 class="customer-referral-summary__title">
      {{ $t('customer.detail.sections.referral') }}
    </h3>
    <ElDescriptions :column="2" border>
      <ElDescriptionsItem :label="$t('customer.detail.invitationCode')">
        {{ display(detail.invitationCode) }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('customer.detail.referralTier')">
        {{ formatReferralTier(detail.referralTier) }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('customer.detail.qualifiedCount')">
        {{ display(detail.qualifiedCount) }}
      </ElDescriptionsItem>
      <ElDescriptionsItem
        :label="$t('customer.detail.directRegistrationCount')"
      >
        {{ display(detail.directRegistrationCount) }}
      </ElDescriptionsItem>
      <ElDescriptionsItem :label="$t('customer.detail.automaticTier')">
        {{
          detail.autoTier ? $t('rbacCommon.enabled') : $t('rbacCommon.disabled')
        }}
      </ElDescriptionsItem>
    </ElDescriptions>
  </section>
</template>

<style scoped>
.customer-referral-summary {
  margin-bottom: 1.5rem;
}

.customer-referral-summary__title {
  margin: 0 0 0.75rem;
  font-size: 0.9375rem;
  font-weight: 600;
}
</style>
