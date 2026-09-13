import type { VxeTableGridColumns } from '#/adapter/vxe-table';
import type { ProviderCallbackLogApi } from '#/api/finance';

import { $t } from '#/locales';

export function useCallbackColumns(): VxeTableGridColumns<ProviderCallbackLogApi.ProviderCallbackLog> {
  return [
    {
      field: 'createTime',
      formatter: 'formatDateTime',
      title: $t('page.finance.fields.created'),
      width: '15%',
    },
    {
      field: 'result',
      showOverflow: false,
      slots: { default: 'callbackResult' },
      title: $t('page.finance.fields.result'),
      width: '14%',
    },
    {
      field: 'paymentType',
      showOverflow: false,
      slots: { default: 'paymentResult' },
      title: $t('page.finance.fields.paymentType'),
      width: '17%',
    },
    {
      field: 'paymentSubTransactionId',
      showOverflow: false,
      slots: { default: 'paymentReferences' },
      title: $t('page.finance.fields.paymentNo'),
      width: '22%',
    },
    {
      field: 'providerAmount',
      title: $t('page.finance.fields.providerAmount'),
      width: '10%',
    },
    {
      field: 'amount',
      title: $t('page.finance.fields.platformAmount'),
      width: '10%',
    },
    {
      field: 'message',
      showOverflow: false,
      slots: { default: 'messageAndAction' },
      title: $t('page.finance.fields.message'),
      width: '22%',
    },
  ];
}
