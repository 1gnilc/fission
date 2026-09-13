import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace PaymentTransactionApi {
  export const PaymentTransactionTypes = ['DEPOSIT', 'WITHDRAWAL'] as const;

  export const PaymentTransactionStatuses = [
    'IN_PROGRESS',
    'COMPLETED',
    'FAILED',
    'CLOSED',
  ] as const;

  export const PaymentOperations = ['COLLECTION', 'TRANSFER'] as const;

  export type PaymentOperation = (typeof PaymentOperations)[number];

  export type PaymentTransactionStatus =
    (typeof PaymentTransactionStatuses)[number];

  export type PaymentTransactionType = (typeof PaymentTransactionTypes)[number];

  export interface PaymentTransactionData {
    requestData: null | string;
    responseData: null | string;
  }

  export interface PaymentTransaction {
    amount: string;
    appId: null | string;
    channelTitle: string;
    completionTime: null | string;
    createTime: string;
    id: string;
    initiatedAt: string;
    operation: PaymentOperation;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    providerTransactionNo: null | string;
    refId: string;
    status: PaymentTransactionStatus;
    transactionNo: string;
    type: PaymentTransactionType;
  }

  export interface PaymentTransactionQuery extends PageParams {
    initiatedFrom?: string;
    initiatedTo?: string;
    provider?: PaymentProvider;
    providerTransactionNo?: string;
    status?: PaymentTransactionStatus;
    transactionNo?: string;
    type?: PaymentTransactionType;
  }
}

export function getPaymentTransactionPage(
  data: PaymentTransactionApi.PaymentTransactionQuery,
) {
  return requestClient.post<
    PageResult<PaymentTransactionApi.PaymentTransaction>
  >('/payment-transaction/page', data);
}

export function getPaymentTransactionData(id: string) {
  return requestClient.post<PaymentTransactionApi.PaymentTransactionData>(
    `/payment-transaction/data/${encodeURIComponent(id)}`,
  );
}
