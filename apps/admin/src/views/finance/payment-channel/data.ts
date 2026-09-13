import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { PaymentChannelApi } from '#/api/finance';

import { $t } from '#/locales';

export function useColumns(): VxeTableGridColumns<PaymentChannelApi.PaymentChannel> {
  return [
    {
      field: 'id',
      title: 'ID',
      width: 100,
    },
    {
      field: 'title',
      minWidth: 160,
      title: $t('page.finance.paymentChannel.fields.title'),
    },
    {
      field: 'priority',
      title: $t('page.finance.paymentChannel.fields.priority'),
      width: 110,
    },
    {
      field: 'provider',
      minWidth: 120,
      title: $t('page.finance.paymentChannel.fields.provider'),
    },
    {
      field: 'providerChannelCode',
      minWidth: 150,
      title: $t('page.finance.paymentChannel.fields.providerChannelCode'),
    },
    {
      field: 'mchId',
      title: $t('page.finance.paymentChannel.fields.mchId'),
      width: 150,
    },
    {
      field: 'appId',
      title: $t('page.finance.paymentChannel.fields.appId'),
      width: 170,
    },
    {
      field: 'collectionEndpoint',
      minWidth: 220,
      title: $t('page.finance.paymentChannel.fields.collectionEndpoint'),
    },
    {
      field: 'collectionOrderQueryEndpoint',
      minWidth: 240,
      title: $t(
        'page.finance.paymentChannel.fields.collectionOrderQueryEndpoint',
      ),
    },
    {
      field: 'transferEndpoint',
      minWidth: 220,
      title: $t('page.finance.paymentChannel.fields.transferEndpoint'),
    },
    {
      field: 'transferOrderQueryEndpoint',
      minWidth: 240,
      title: $t(
        'page.finance.paymentChannel.fields.transferOrderQueryEndpoint',
      ),
    },
    {
      field: 'mchBalanceQueryEndpoint',
      minWidth: 240,
      title: $t('page.finance.paymentChannel.fields.mchBalanceQueryEndpoint'),
    },
    {
      field: 'availableBalance',
      title: $t('page.finance.paymentChannel.fields.availableBalance'),
      width: 160,
    },
    {
      align: 'center',
      field: 'enabled',
      slots: { default: 'enabled' },
      title: $t('page.finance.fields.status'),
      width: 100,
    },
    {
      field: 'operation',
      fixed: 'right',
      slots: { default: 'action' },
      title: $t('page.rbacCommon.actions'),
      width: 240,
    },
  ];
}
