import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { SettingApi } from '#/api';

import { $t } from '#/locales';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
          {
            label: 'COMPUTE_WALLET_EARNING_TIERS',
            value: 'COMPUTE_WALLET_EARNING_TIERS',
          },
          {
            label: 'COMPUTE_WALLET_EARNING_RATE',
            value: 'COMPUTE_WALLET_EARNING_RATE',
          },
          {
            label: 'REG_GIFT_AMOUNT',
            value: 'REG_GIFT_AMOUNT',
          },
          {
            label: 'SUPPORT_HOURS',
            value: 'SUPPORT_HOURS',
          },
          {
            label: 'TELEGRAM_CHANNEL_LINK',
            value: 'TELEGRAM_CHANNEL_LINK',
          },
          {
            label: 'TELEGRAM_SUPPORT_LINK',
            value: 'TELEGRAM_SUPPORT_LINK',
          },
        ],
      },
      fieldName: 'name',
      label: $t('page.settingLog.filters.name'),
    },
    {
      component: 'InputNumber',
      componentProps: { controls: false, min: 1, precision: 0 },
      fieldName: 'adminId',
      label: $t('page.settingLog.filters.adminId'),
    },
    {
      component: 'DateTimeRange',
      componentProps: {
        clearable: true,
        endPlaceholder: $t('page.settingLog.filters.to'),
        startPlaceholder: $t('page.settingLog.filters.from'),
      },
      fieldName: 'createTimeRange',
      label: $t('page.settingLog.table.createTime'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<SettingApi.SettingLog> {
  return [
    {
      field: 'name',
      minWidth: 240,
      title: $t('page.settingLog.table.name'),
    },
    {
      field: 'oldValue',
      minWidth: 150,
      title: $t('page.settingLog.table.oldValue'),
    },
    {
      field: 'newValue',
      minWidth: 150,
      title: $t('page.settingLog.table.newValue'),
    },
    {
      field: 'adminId',
      minWidth: 130,
      title: $t('page.settingLog.table.adminId'),
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      minWidth: 180,
      title: $t('page.settingLog.table.createTime'),
    },
  ];
}
