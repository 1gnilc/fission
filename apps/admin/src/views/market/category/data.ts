import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { MarketApi } from '#/api/market';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<MarketApi.ProductCategory> {
  return [
    {
      field: 'name',
      minWidth: 220,
      title: $t('marketCategory.table.name'),
    },
    {
      field: 'code',
      minWidth: 180,
      title: $t('marketCategory.table.code'),
    },
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('marketCommon.createTime'),
      width: 180,
    },
    {
      align: 'center',
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('rbacCommon.actions'),
      width: 160,
    },
  ];
}
