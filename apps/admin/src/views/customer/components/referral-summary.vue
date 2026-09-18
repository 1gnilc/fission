<script setup lang="ts">
import type { CustomerApi } from '#/api/customer';

import { ElDescriptions, ElDescriptionsItem } from 'element-plus';

import { $t } from '#/locales';

import { formatReferralTier } from '../data';

/** 客户推荐资料摘要展示输入，允许列表和详情复用。 */
interface Props {
  /** 需要展示的客户邀请及等级数据。 */
  detail: {
    /** 是否在新增合格直推时自动晋升推荐等级。 */
    autoTier: boolean;
    /** 直接邀请注册的客户数量，以十进制整数字符串传输。 */
    directRegistrationCount: string;
    /** 客户邀请码；列表场景未提供时省略。 */
    invitationCode?: string;
    /** 合格直推客户数量，以十进制整数字符串传输。 */
    qualifiedCount: string;
    /** 当前推荐等级；普通等级为 REGULAR。 */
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
