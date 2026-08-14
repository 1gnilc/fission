<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { CustomerApi } from '#/api';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer } from '@vben/common-ui';

import { ElMessage, ElMessageBox } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import {
  getCustomerPage,
  resetCustomerPaymentPassword,
  updateCustomerStatus,
} from '#/api';
import { $t } from '#/locales';

import { useColumns, useGridFormSchema } from './data';
import Detail from './modules/detail.vue';
import Password from './modules/password.vue';

const { hasAccessByCodes } = useAccess();

const [DetailDrawer, detailDrawerApi] = useVbenDrawer({
  connectedComponent: Detail,
  destroyOnClose: true,
});
const [PasswordDrawer, passwordDrawerApi] = useVbenDrawer({
  connectedComponent: Password,
  destroyOnClose: true,
});

const [Grid, gridApi] = useVbenVxeGrid<CustomerApi.Summary>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
  },
  gridOptions: {
    columns: useColumns(
      hasAccessByCodes(['customer:status:update']) ? onStatusChange : undefined,
    ),
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          const result = await getCustomerPage({
            currentPage: page.currentPage,
            pageSize: page.pageSize,
            ...args,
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

function openPassword(row: CustomerApi.Summary) {
  passwordDrawerApi.setData({ customerId: row.id }).open();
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
    <PasswordDrawer @success="refresh" />
    <Grid :table-title="$t('page.customer.title')">
      <template #phone="{ row }">
        <span class="whitespace-nowrap">
          +{{ row.dialCode }} {{ row.phone }}
        </span>
      </template>

      <template #balance="{ row }">
        <span class="tabular-nums">{{ row.currency }} {{ row.balance }}</span>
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

      <template #regNetwork="{ row }">
        {{
          formatNetwork(
            row.regIp,
            row.regCountryCode,
            row.regRegion,
            row.regCity,
          )
        }}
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
          ]"
          align="center"
        />
      </template>
    </Grid>
  </Page>
</template>
