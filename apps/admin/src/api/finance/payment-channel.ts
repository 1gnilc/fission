import type { PaymentProvider } from './payment-provider';

import { requestClient } from '#/api/request';

export namespace PaymentChannelApi {
  export interface PaymentChannel {
    availableBalance: null | string;
    collectionEndpoint: string;
    collectionOrderQueryEndpoint: null | string;
    enabled: boolean;
    id: string;
    mchId: string;
    appId: null | string;
    priority: number;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    title: string;
    transferEndpoint: string;
    transferOrderQueryEndpoint: null | string;
    mchBalanceQueryEndpoint: null | string;
  }

  export type PaymentChannelInput = Omit<
    PaymentChannel,
    'appId' | 'availableBalance' | 'id' | 'providerChannelCode'
  > & {
    appId?: null | string;
    collectionOrderQuerySecret?: string;
    collectionSecret?: string;
    mchBalanceQuerySecret?: string;
    providerChannelCode?: null | string;
    transferOrderQuerySecret?: string;
    transferSecret?: string;
  };

  export interface MchBalanceQueryResult {
    availableAmount: string;
    frozenAmount: null | string;
    queriedAt: string;
    totalAmount: null | string;
  }
}

export function getPaymentChannels() {
  return requestClient.post<PaymentChannelApi.PaymentChannel[]>(
    '/payment-channel/list',
  );
}

export function getPaymentChannel(id: string) {
  return requestClient.post<PaymentChannelApi.PaymentChannel>(
    `/payment-channel/info/${encodeURIComponent(id)}`,
  );
}

export function createPaymentChannel(
  data: PaymentChannelApi.PaymentChannelInput,
) {
  return requestClient.post<string>('/payment-channel/create', data);
}

export function updatePaymentChannel(
  id: string,
  data: PaymentChannelApi.PaymentChannelInput,
) {
  return requestClient.post<null>(
    `/payment-channel/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function queryPaymentChannelMchBalance(id: string) {
  return requestClient.post<PaymentChannelApi.MchBalanceQueryResult>(
    `/payment-channel/query-mch-balance/${encodeURIComponent(id)}`,
  );
}
