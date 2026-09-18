<script setup lang="ts">
import type { CustomerApi } from '#/api/customer';

import { ref } from 'vue';

import { useVbenDrawer, VbenButton } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { ElAlert, ElTabPane, ElTabs } from 'element-plus';

import { getCustomerTeamInfo } from '#/api/customer';
import { $t } from '#/locales';

import ReferralSummary from './referral-summary.vue';
import CustomerTeam from './team.vue';

const customerId = ref('');
const teamInfo = ref<CustomerApi.TeamInfo>();
const loading = ref(false);
const failed = ref(false);

const [Drawer, drawerApi] = useVbenDrawer({
  footer: false,
  async onOpenChange(open) {
    if (!open) {
      teamInfo.value = undefined;
      return;
    }
    /** 打开客户操作抽屉时传入的目标身份。 */
    customerId.value = drawerApi.getData<{
      /** 本次操作或查看的客户 ID，以十进制字符串传输。 */
      customerId: string;
    }>().customerId;
    drawerApi.setState({ title: $t('customer.drawer.teamTitle') });
    await load();
  },
});

async function load() {
  loading.value = true;
  failed.value = false;
  try {
    teamInfo.value = await getCustomerTeamInfo(customerId.value);
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <Drawer class="w-full sm:max-w-6xl">
    <ElAlert
      v-if="failed"
      :title="$t('customer.messages.teamInfoFailed')"
      type="error"
      show-icon
    >
      <template #default>
        <VbenButton size="sm" variant="outline" @click="load">
          <IconifyIcon icon="lucide:refresh-cw" class="mr-2 size-4" />
          {{ $t('customer.actions.retry') }}
        </VbenButton>
      </template>
    </ElAlert>

    <div v-else v-loading="loading" class="customer-team-drawer min-h-40">
      <template v-if="teamInfo">
        <ReferralSummary :detail="teamInfo" />

        <section class="customer-team-drawer__section">
          <h3 class="customer-team-drawer__section-title">
            {{ $t('customer.detail.sections.team') }}
          </h3>
          <p class="customer-team-drawer__count-hint">
            {{ $t('customer.team.countHint') }}
          </p>
          <ElTabs>
            <ElTabPane
              :label="
                $t('customer.team.level1', {
                  everDepositedCustomerCount:
                    teamInfo.level1EverDepositedCustomerCount,
                  teamCount: teamInfo.level1TeamCount,
                })
              "
            >
              <CustomerTeam :customer-id="customerId" :level="1" />
            </ElTabPane>
            <ElTabPane
              :label="
                $t('customer.team.level2', {
                  everDepositedCustomerCount:
                    teamInfo.level2EverDepositedCustomerCount,
                  teamCount: teamInfo.level2TeamCount,
                })
              "
            >
              <CustomerTeam :customer-id="customerId" :level="2" />
            </ElTabPane>
            <ElTabPane
              :label="
                $t('customer.team.level3', {
                  everDepositedCustomerCount:
                    teamInfo.level3EverDepositedCustomerCount,
                  teamCount: teamInfo.level3TeamCount,
                })
              "
            >
              <CustomerTeam :customer-id="customerId" :level="3" />
            </ElTabPane>
          </ElTabs>
        </section>
      </template>
    </div>
  </Drawer>
</template>

<style scoped>
.customer-team-drawer {
  padding-bottom: 1rem;
}

.customer-team-drawer__section-title {
  margin: 0 0 0.75rem;
  font-size: 0.9375rem;
  font-weight: 600;
}

.customer-team-drawer__count-hint {
  margin: -0.25rem 0 0.75rem;
  font-size: 0.8125rem;
  color: hsl(var(--muted-foreground));
}
</style>
