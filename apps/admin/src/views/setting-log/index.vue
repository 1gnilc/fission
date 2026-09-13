<script setup lang="ts">
import type { VxeTableGridOptions } from '#/adapter/vxe-table';
import type { SettingApi } from '#/api/setting';

import { Page } from '@vben/common-ui';
import { trimToNull } from '@vben/utils';

import { useVbenVxeGrid } from '#/adapter/vxe-table';
import { getSettingLogPage } from '#/api/setting';
import { $t } from '#/locales';

import { toUtcRange } from '../query';
import { useColumns, useGridFormSchema } from './data';

const [Grid] = useVbenVxeGrid<SettingApi.SettingLog>({
  formOptions: {
    schema: useGridFormSchema(),
    submitOnChange: false,
  },
  gridOptions: {
    columns: useColumns(),
    height: 'auto',
    pagerConfig: {},
    proxyConfig: {
      ajax: {
        async query({ page }, args) {
          const createTimeRange = toUtcRange(args.createTimeRange);
          const filters = trimToNull({
            name: args.name,
          });
          const result = await getSettingLogPage({
            adminId:
              typeof args.adminId === 'string' && args.adminId !== ''
                ? args.adminId
                : undefined,
            createTimeFrom: createTimeRange.from,
            createTimeTo: createTimeRange.to,
            currentPage: page.currentPage,
            name: filters.name,
            pageSize: page.pageSize,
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
  } as VxeTableGridOptions<SettingApi.SettingLog>,
});
</script>

<template>
  <Page auto-content-height>
    <Grid :table-title="$t('page.settingLog.title')" />
  </Page>
</template>
