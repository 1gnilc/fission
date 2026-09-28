<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { LotteryApi } from '#/api';

import { useAccess } from '@vben/access';
import { Page, useVbenDrawer, VbenButton } from '@vben/common-ui';

import { ElMessage, ElMessageBox, ElTag } from 'element-plus';

import { useVbenVxeGrid, VbenTableAction } from '#/adapter/vxe-table';
import { getLotteryRoundPage, setLotteryActivity } from '#/api';
import { $t } from '#/locales';

import { useColumns, useSearchSchema } from './data';
import { lotteryProgressMessageKeys } from './message-keys';
import Form from './modules/form.vue';
import Winners from './modules/winners.vue';

const { hasAccessByCodes } = useAccess();
const [FormDrawer, formDrawer] = useVbenDrawer({
  connectedComponent: Form,
  destroyOnClose: true,
});
const [WinnersDrawer, winnersDrawer] = useVbenDrawer({
  connectedComponent: Winners,
  destroyOnClose: true,
});
const [Grid, gridApi] = useVbenVxeGrid<LotteryApi.Round>({
  formOptions: { schema: useSearchSchema(), submitOnChange: true },
  gridOptions: {
    columns: useColumns(changeActivity, (_status, row) =>
      hasAccessByCodes([
        row.activityStatus === 'ENABLED' ? 'lottery:disable' : 'lottery:enable',
      ]),
    ),
    height: 'auto',
    pagerConfig: {},
    rowConfig: { keyField: 'id' },
    toolbarConfig: { custom: true, refresh: true },
    proxyConfig: {
      ajax: {
        async query({ page }, filters) {
          const result = await getLotteryRoundPage({
            ...filters,
            currentPage: page.currentPage,
            pageSize: page.pageSize,
          });
          return { list: result.list, total: result.totalCount };
        },
      },
    },
  } satisfies VxeTableGridOptions<LotteryApi.Round>,
});

function edit(row?: LotteryApi.Round) {
  formDrawer.setData({ id: row?.id }).open();
}
function copy(row: LotteryApi.Round) {
  formDrawer.setData({ copyFromId: row.id }).open();
}
function showWinners(row: LotteryApi.Round) {
  winnersDrawer.setData({ id: row.id }).open();
}
function refresh() {
  void gridApi.query();
}

async function changeActivity(
  status: LotteryApi.ActivityStatus,
  row: LotteryApi.Round,
) {
  const enabled = status === 'ENABLED';
  try {
    await ElMessageBox.confirm(
      $t(
        enabled ? 'page.lottery.enableConfirm' : 'page.lottery.disableConfirm',
      ),
      $t('page.lottery.activity'),
      { type: 'warning' },
    );
  } catch {
    return false;
  }
  await setLotteryActivity(row.id, enabled);
  ElMessage.success($t('page.lottery.saveSuccess'));
  return true;
}
</script>

<template>
  <Page auto-content-height>
    <FormDrawer @success="refresh" />
    <WinnersDrawer @success="refresh" />
    <Grid :table-title="$t('page.lottery.title')">
      <template #toolbar-tools>
        <VbenButton v-access:code="'lottery:create'" @click="edit()">
          {{ $t('page.lottery.create') }}
        </VbenButton>
      </template>
      <template #progress="{ row }">
        <ElTag effect="plain">
          {{ $t(lotteryProgressMessageKeys[row.progressStatus]) }}
        </ElTag>
      </template>
      <template #actions="{ row }">
        <VbenTableAction
          :actions="[
            {
              auth: 'lottery:update',
              text: $t(
                row.progressStatus === 'SETTLED'
                  ? 'page.lottery.details'
                  : 'page.lottery.edit',
              ),
              onClick: () => edit(row),
            },
            {
              auth: 'lottery:create',
              text: $t('page.lottery.copy'),
              onClick: () => copy(row),
            },
            {
              text: $t('page.lottery.winners'),
              onClick: () => showWinners(row),
            },
          ]"
        />
      </template>
    </Grid>
  </Page>
</template>
