<script setup lang="ts">
import type { CustomerBalanceOperation } from './data';

import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api';

import { ref } from 'vue';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer } from '@vben/common-ui';

import { ElMessage, ElMessageBox, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  enableCustomerAutomaticTier,
  getCustomerPage,
  resetCustomerPaymentPassword,
  updateCustomerAgent,
  updateCustomerRealCustomer,
  updateCustomerStatus,
} from '#/api';
import { $t } from '#/locales';

import { toUtcRange } from '../query';
import { formatReferralTier, useColumns, useGridFormSchema } from './data';
import Balance from './modules/balance.vue';
import DailyEarningRate from './modules/daily-earning-rate.vue';
import Detail from './modules/detail.vue';
import Password from './modules/password.vue';
import ReferralTier from './modules/referral-tier.vue';
import CustomerTeamDrawer from './modules/team-drawer.vue';
import WithdrawalAccount from './modules/withdrawal-account.vue';

const { hasAccessByCodes } = useAccess();
const automaticTierUpdatingIds = ref(new Set<string>());

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});
const [TeamDrawer, teamDrawerApi] = useVbenDrawer({
  connectedComponent: CustomerTeamDrawer,
  destroyOnClose: true,
});
const [PasswordDrawer, passwordDrawerApi] = useVbenDrawer({
  connectedComponent: Password,
  destroyOnClose: true,
});
const [BalanceDrawer, balanceDrawerApi] = useVbenDrawer({
  connectedComponent: Balance,
  destroyOnClose: true,
});
const [ReferralTierDrawer, referralTierDrawerApi] = useVbenDrawer({
  connectedComponent: ReferralTier,
  destroyOnClose: true,
});
const [DailyEarningRateDrawer, dailyEarningRateDrawerApi] = useVbenDrawer({
  connectedComponent: DailyEarningRate,
  destroyOnClose: true,
});
const [WithdrawalAccountDrawer, withdrawalAccountDrawerApi] = useVbenDrawer({
  connectedComponent: WithdrawalAccount,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<CustomerApi.Summary>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
    collapsed: true,
  },
  gridOptions: {
    columns: useColumns(
      hasAccessByCodes(['customer:status:update']) ? onStatusChange : undefined,
      hasAccessByCodes(['customer:real-customer:update'])
        ? onRealCustomerChange
        : undefined,
    ),
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          const { activeRange, registeredRange, ...filters } = args;
          const active = toUtcRange(activeRange);
          const registered = toUtcRange(registeredRange);
          const result = await getCustomerPage({
            ...filters,
            currentPage: page.currentPage,
            pageSize: page.pageSize,
            activeTimeFrom: active.from,
            activeTimeTo: active.to,
            createTimeFrom: registered.from,
            createTimeTo: registered.to,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
      showLoading: false,
    },
    rowConfig: { keyField: 'id' },
    toolbarConfig: {
      custom: true,
      refresh: true,
      search: true,
      zoom: true,
    },
  } as VxeTableGridOptions<CustomerApi.Summary>,
});

function openDetail(row: CustomerApi.Summary) {
  detailDrawerApi.setData({ customerId: row.id }).open();
}

function openTeam(row: CustomerApi.Summary) {
  teamDrawerApi.setData({ customerId: row.id }).open();
}

function openPassword(row: CustomerApi.Summary) {
  passwordDrawerApi.setData({ customerId: row.id }).open();
}

function openBalance(
  row: CustomerApi.Summary,
  operation: CustomerBalanceOperation,
) {
  balanceDrawerApi
    .setData({
      customerId: row.id,
      customerName: row.nickname,
      operation,
    })
    .open();
}

function openReferralTier(row: CustomerApi.Summary) {
  referralTierDrawerApi
    .setData({ customerId: row.id, tier: row.referralTier })
    .open();
}

function openDailyEarningRate(row: CustomerApi.Summary) {
  dailyEarningRateDrawerApi.setData({ customerId: row.id }).open();
}

function openWithdrawalAccount(row: CustomerApi.Summary) {
  withdrawalAccountDrawerApi.setData({ customerId: row.id }).open();
}

async function enableAutomaticTier(row: CustomerApi.Summary) {
  if (row.autoTier || automaticTierUpdatingIds.value.has(row.id)) return;
  try {
    await ElMessageBox.confirm(
      $t('page.customer.messages.automaticTierConfirm', {
        name: row.nickname,
      }),
      $t('page.customer.actions.enableAutomaticTier'),
      { type: 'warning' },
    );
  } catch {
    return;
  }

  automaticTierUpdatingIds.value = new Set([
    ...automaticTierUpdatingIds.value,
    row.id,
  ]);
  try {
    await enableCustomerAutomaticTier(row.id);
    ElMessage.success($t('page.customer.messages.automaticTierSuccess'));
    refresh();
  } finally {
    const remaining = new Set(automaticTierUpdatingIds.value);
    remaining.delete(row.id);
    automaticTierUpdatingIds.value = remaining;
  }
}

async function onStatusChange(status: boolean, row: CustomerApi.Summary) {
  try {
    await ElMessageBox.confirm(
      $t('page.customer.messages.statusConfirm', {
        name: row.nickname,
        status: status
          ? $t('page.rbacCommon.enabled')
          : $t('page.rbacCommon.disabled'),
      }),
      $t('page.customer.messages.statusTitle'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  await updateCustomerStatus(row.id, status);
  ElMessage.success($t('page.customer.messages.statusSuccess'));
  return true;
}

async function onRealCustomerChange(
  realCustomer: boolean,
  row: CustomerApi.Summary,
) {
  try {
    await ElMessageBox.confirm(
      $t('page.customer.messages.realCustomerConfirm', {
        name: row.nickname,
      }),
      $t('page.customer.messages.realCustomerTitle'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  await updateCustomerRealCustomer(row.id, realCustomer);
  ElMessage.success($t('page.customer.messages.realCustomerSuccess'));
  return true;
}

async function toggleAgent(row: CustomerApi.Summary) {
  const agent = !row.agent;
  try {
    await ElMessageBox.confirm(
      $t('page.customer.messages.agentConfirm', { name: row.nickname }),
      $t('page.customer.messages.agentTitle'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  await updateCustomerAgent(row.id, agent);
  ElMessage.success($t('page.customer.messages.agentSuccess'));
  refresh();
}

async function resetPaymentPassword(row: CustomerApi.Summary) {
  try {
    await ElMessageBox.confirm(
      $t('page.customer.messages.paymentPasswordResetConfirm', {
        name: row.nickname,
      }),
      $t('page.customer.messages.paymentPasswordResetTitle'),
      { type: 'warning' },
    );
  } catch {
    return;
  }
  await resetCustomerPaymentPassword(row.id);
  ElMessage.success($t('page.customer.messages.paymentPasswordResetSuccess'));
  refresh();
}

function refresh() {
  void gridApi.query();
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
  <Page auto-content-height>
    <DetailDrawer />
    <TeamDrawer />
    <PasswordDrawer @success="refresh" />
    <BalanceDrawer @success="refresh" />
    <ReferralTierDrawer @success="refresh" />
    <DailyEarningRateDrawer @success="refresh" />
    <WithdrawalAccountDrawer />
    <Grid :table-title="$t('page.customer.title')">
      <template #phone="{ row }">
        <span
          class="customer-list__phone"
          :class="{
            'customer-list__phone--danger': row.countryAbnormal,
            'customer-list__phone--warning':
              !row.countryAbnormal && row.everDeposited,
          }"
        >
          +{{ row.dialCode }} {{ row.phone }}
        </span>
      </template>

      <template #balance="{ row }">
        <span class="tabular-nums">{{ row.currency }} {{ row.balance }}</span>
      </template>

      <template #referrerPhone="{ row }">
        <span class="whitespace-nowrap">
          {{
            row.referrerDialCode && row.referrerPhone
              ? `+${row.referrerDialCode} ${row.referrerPhone}`
              : '-'
          }}
        </span>
      </template>

      <template #depositTotal="{ row }">
        <span class="tabular-nums">
          {{ row.currency }} {{ row.depositTotal }}
        </span>
      </template>

      <template #withdrawTotal="{ row }">
        <span class="tabular-nums">
          {{ row.currency }} {{ row.withdrawTotal }}
        </span>
      </template>

      <template #online="{ row }">
        <ElTag :type="row.online ? 'success' : 'info'" effect="plain">
          {{
            row.online
              ? $t('page.customer.detail.onlineValue')
              : $t('page.customer.detail.offlineValue')
          }}
        </ElTag>
      </template>

      <template #referralTier="{ row }">
        {{ formatReferralTier(row.referralTier) }}
      </template>

      <template #directCount="{ row }">
        <span class="tabular-nums">
          {{ row.directRegistrationCount ?? '0' }}/{{
            row.qualifiedCount ?? '0'
          }}
        </span>
      </template>

      <template #activeNetwork="{ row }">
        {{
          formatNetwork(
            row.activeIp,
            row.activeCountryCode,
            row.activeRegion,
            row.activeCity,
          )
        }}
      </template>

      <template #action="{ row }">
        <VbenTableAction
          :actions="[
            {
              text: $t('page.customer.actions.detail'),
              onClick: () => openDetail(row),
            },
            {
              text: $t('page.customer.actions.team'),
              onClick: () => openTeam(row),
            },
          ]"
          :dropdown-actions="[
            {
              auth: 'customer:password:replace',
              text: $t('page.customer.actions.replacePassword'),
              onClick: () => openPassword(row),
            },
            {
              auth: 'customer:payment-password:reset',
              text: $t('page.customer.actions.resetPaymentPassword'),
              onClick: () => resetPaymentPassword(row),
            },
            {
              auth: 'customer:agent:update',
              text: row.agent
                ? $t('page.customer.actions.setNonAgent')
                : $t('page.customer.actions.setAgent'),
              onClick: () => toggleAgent(row),
            },
            {
              auth: 'customer:balance:add',
              text: $t('page.customer.actions.addBalance'),
              onClick: () => openBalance(row, 'ADD'),
            },
            {
              auth: 'customer:balance:deduct',
              text: $t('page.customer.actions.deductBalance'),
              onClick: () => openBalance(row, 'DEDUCT'),
            },
            {
              auth: 'customer:referral-tier:update',
              text: $t('page.customer.actions.updateReferralTier'),
              onClick: () => openReferralTier(row),
            },
            {
              auth: 'customer:referral-tier:automatic',
              disabled: Boolean(row.autoTier),
              loading: automaticTierUpdatingIds.has(row.id),
              text: $t('page.customer.actions.enableAutomaticTier'),
              onClick: () => enableAutomaticTier(row),
            },
            {
              auth: 'customer:daily-earning-rate:update',
              text: $t('page.customer.actions.updateDailyEarningRate'),
              onClick: () => openDailyEarningRate(row),
            },
            {
              auth: 'customer:withdrawal-account:manage',
              text: $t('page.customer.actions.manageWithdrawalAccount'),
              onClick: () => openWithdrawalAccount(row),
            },
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>

<style scoped>
.customer-list__phone {
  white-space: nowrap;
}

.customer-list__phone--danger {
  font-weight: 600;
  color: var(--el-color-danger);
}

.customer-list__phone--warning {
  font-weight: 600;
  color: var(--el-color-warning);
}
</style>
