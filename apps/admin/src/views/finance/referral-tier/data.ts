import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { SettingApi } from '#/api';

import { $t } from '#/locales';

export type ReferralTierRow = Omit<
  SettingApi.ReferralTierRule,
  'rate' | 'threshold'
> & {
  rate: number;
  threshold: number;
};

export function useColumns(): VxeTableGridColumns<ReferralTierRow> {
  return [
    {
      field: 'tier',
      slots: { default: 'tier' },
      title: $t('page.finance.fields.tier'),
      width: 180,
    },
    {
      field: 'threshold',
      slots: { default: 'threshold' },
      title: $t('page.finance.fields.threshold'),
    },
    {
      field: 'rate',
      slots: { default: 'rate' },
      title: $t('page.finance.fields.rate'),
    },
  ];
}
