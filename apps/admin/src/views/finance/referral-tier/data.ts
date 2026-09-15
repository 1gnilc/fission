import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { SettingApi } from '#/api/setting';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<SettingApi.ReferralTierRule> {
  return [
    {
      field: 'tier',
      slots: { default: 'tier' },
      title: $t('finance.fields.tier'),
      width: 180,
    },
    {
      field: 'threshold',
      slots: { default: 'threshold' },
      title: $t('finance.fields.threshold'),
    },
    {
      field: 'rate',
      slots: { default: 'rate' },
      title: $t('finance.fields.rate'),
    },
  ];
}
