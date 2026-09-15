import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { ProviderCallbackLogApi } from '#/api/finance';

import { $t } from '#/locales';

export function useCallbackColumns(): VxeTableGridColumns<ProviderCallbackLogApi.ProviderCallbackLog> {
  return [
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('finance.fields.created'),
      width: '15%',
    },
    {
      field: 'result',
      showOverflow: false,
      slots: { default: 'callbackResult' },
      title: $t('finance.fields.result'),
      width: '14%',
    },
    {
      field: 'paymentType',
      showOverflow: false,
      slots: { default: 'paymentResult' },
      title: $t('finance.fields.paymentType'),
      width: '17%',
    },
    {
      field: 'paymentSubTransactionId',
      showOverflow: false,
      slots: { default: 'paymentReferences' },
      title: $t('finance.fields.paymentNo'),
      width: '22%',
    },
    {
      field: 'providerAmount',
      title: $t('finance.fields.providerAmount'),
      width: '10%',
    },
    {
      field: 'amount',
      title: $t('finance.fields.platformAmount'),
      width: '10%',
    },
    {
      field: 'message',
      showOverflow: false,
      slots: { default: 'messageAndAction' },
      title: $t('finance.fields.message'),
      width: '22%',
    },
  ];
}
