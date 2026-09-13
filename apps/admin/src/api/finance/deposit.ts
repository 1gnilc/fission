import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace DepositApi {
  export const DepositSources = ['PROVIDER', 'ADMIN'] as const;

  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;

  export type DepositSource = (typeof DepositSources)[number];

  export type DepositStatus = (typeof DepositStatuses)[number];

  export interface Deposit {
    appId: null | string;
    channelTitle: string;
    createTime: string;
    credit: string;
    customerId: string;
    dialCode: string;
    gift: string;
    id: string;
    nickname: string;
    paymentChannelId: string;
    paidTime: null | string;
    paidAmount: string;
    phone: string;
    principal: string;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    source: DepositSource | null;
    status: DepositStatus;
    transactionNo: string;
  }

  export interface DepositDetail {
    callbackUrl: string;
    checkoutUrl: null | string;
    collectionRedirectUrl: string;
    completionReason: null | string;
    paymentTransactionId: string;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    providerTransactionNo: null | string;
    transactionStatus: 'CLOSED' | 'COMPLETED' | 'IN_PROGRESS';
  }

  export interface DepositQuery extends PageParams {
    paymentChannelId?: string;
    createdFrom?: string;
    createdTo?: string;
    dialCode?: string;
    paidFrom?: string;
    paidTo?: string;
    phone?: string;
    principalMax?: string;
    principalMin?: string;
    source?: DepositSource;
    status?: DepositStatus;
    transactionNo?: string;
  }

  export type CollectionOrderStatus = 'FAILED' | 'SUCCEEDED' | 'UNPAID';

  export interface CollectionOrderQueryResult {
    originalAmount: string;
    paidAmount: string;
    providerTransactionNo: string;
    queriedAt: string;
    status: CollectionOrderStatus;
  }
}

export function getAdminDepositPage(data: DepositApi.DepositQuery) {
  return requestClient.post<PageResult<DepositApi.Deposit>>(
    '/deposit-admin/page',
    data,
  );
}

export function getAdminDepositDetail(transactionNo: string) {
  return requestClient.post<DepositApi.DepositDetail>(
    `/deposit-admin/info/${encodeURIComponent(transactionNo)}`,
  );
}

export function completeAdminDeposit(
  transactionNo: string,
  providerAmount: string,
  reason: string,
) {
  return requestClient.post<null>(
    `/deposit-admin/complete/${encodeURIComponent(transactionNo)}`,
    { providerAmount, reason },
  );
}

export function queryAdminDepositOrder(transactionNo: string) {
  return requestClient.post<DepositApi.CollectionOrderQueryResult>(
    `/deposit-admin/query-order/${encodeURIComponent(transactionNo)}`,
  );
}
