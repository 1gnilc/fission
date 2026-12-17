import type { VbenFormSchema } from '#/adapter/form';
import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { SettingApi } from '#/api';

import { $t } from '#/locales';
import {
  formatCashBonusSettingName,
  formatCashBonusSettingValue,
  settingDefinitions,
} from '#/views/cash-bonus/settings/data';

function cashBonusSettingField(name: string) {
  return settingDefinitions.find((setting) => setting.name === name)?.field;
}

function settingLabel(name: string) {
  const field = cashBonusSettingField(name);
  return field
    ? $t('cash-bonus.settings.logLabel', {
        field: formatCashBonusSettingName(field),
      })
    : name;
}

function settingValue(name: string, value: null | string) {
  const field = cashBonusSettingField(name);
  return field && value !== null
    ? formatCashBonusSettingValue(field, value)
    : (value ?? '');
}

export function useGridFormSchema(): VbenFormSchema[] {
  return [
    {
      component: 'Select',
      componentProps: {
        clearable: true,
        filterable: true,
        options: [
          ...settingDefinitions.map(({ name }) => ({
            label: settingLabel(name),
            value: name,
          })),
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
      formatter: ({ row }) => settingLabel(row.name),
      minWidth: 240,
      title: $t('page.settingLog.table.name'),
    },
    {
      field: 'oldValue',
      formatter: ({ row }) => settingValue(row.name, row.oldValue),
      minWidth: 150,
      title: $t('page.settingLog.table.oldValue'),
    },
    {
      field: 'newValue',
      formatter: ({ row }) => settingValue(row.name, row.newValue),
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
