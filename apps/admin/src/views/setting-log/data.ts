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
      component: 'Input',
      componentProps: { inputmode: 'numeric' },
      fieldName: 'adminId',
      label: $t('page.settingLog.filters.adminId'),
    },
    {
      component: 'DatePicker',
      componentProps: {
        clearable: true,
        format: 'YYYY-MM-DD HH:mm:ss',
        placeholder: $t('page.settingLog.filters.currentTimezone'),
        type: 'datetime',
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
      },
      fieldName: 'createTimeFrom',
      label: $t('page.settingLog.filters.from'),
    },
    {
      component: 'DatePicker',
      componentProps: {
        clearable: true,
        format: 'YYYY-MM-DD HH:mm:ss',
        placeholder: $t('page.settingLog.filters.currentTimezone'),
        type: 'datetime',
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
      },
      fieldName: 'createTimeTo',
      label: $t('page.settingLog.filters.to'),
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
