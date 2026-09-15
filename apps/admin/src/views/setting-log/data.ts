import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { SettingApi } from '#/api/setting';

import { $t } from '#/locales';

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        options: [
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
      label: $t('settingLog.filters.name'),
    },
    {
      component: 'Input',
      componentProps: { inputmode: 'numeric' },
      fieldName: 'adminId',
      label: $t('settingLog.filters.adminId'),
    },
    {
      component: 'DateTimeRange',
      componentProps: {
        clearable: true,
        endPlaceholder: $t('settingLog.filters.to'),
        startPlaceholder: $t('settingLog.filters.from'),
      },
      fieldName: 'createTimeRange',
      label: $t('settingLog.table.createTime'),
    },
  ];
}

export function useColumns(): VxeTableGridColumns<SettingApi.SettingLog> {
  return [
    {
      field: 'name',
      minWidth: 240,
      title: $t('settingLog.table.name'),
    },
    {
      field: 'oldValue',
      minWidth: 150,
      title: $t('settingLog.table.oldValue'),
    },
    {
      field: 'newValue',
      minWidth: 150,
      title: $t('settingLog.table.newValue'),
    },
    {
      field: 'adminId',
      minWidth: 130,
      title: $t('settingLog.table.adminId'),
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      minWidth: 180,
      title: $t('settingLog.table.createTime'),
    },
  ];
}
