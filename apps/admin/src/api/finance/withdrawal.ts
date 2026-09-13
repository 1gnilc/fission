import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace WithdrawalApi {
  export type PaymentCompletionSource = 'ADMIN' | 'PROVIDER';

  export type TransferOrderStatus =
    | 'ACCEPTED'
    | 'FAILED'
    | 'PROCESSING'
    | 'REJECTED'
    | 'SUCCEEDED';

  export const WithdrawalStatuses = [
    'PENDING',
    'APPROVED',
    'TRANSFER_INITIATING',
    'TRANSFERRING',
    'TRANSFER_RETRY_PENDING',
    'REJECTED',
    'PAID',
    'TRANSFER_FAILED',
  ] as const;
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];
  export interface WithdrawalPendingCount {
    count: string;
  }

  export interface WithdrawalRecord {
    accountHolder: string;
    accountNumber: string;
    amount: string;
    bankName: null | string;
    createTime: string;
    customerId: string;
    dialCode: string;
    errorMsg: null | string;
    fee: string;
    id: string;
    netAmount: string;
    nickname: string;
    paidTime: null | string;
    paymentBankId: string;
    paymentChannelId: null | string;
    channelTitle: null | string;
    phone: string;
    provider: null | PaymentProvider;
    providerChannelCode: null | string;
    transactionNo: null | string;
    rejectionReason: null | string;
    remark: null | string;
    reviewTime: null | string;
    status: WithdrawalStatus;
    terminationReason: null | string;
  }

  export interface TransferAttempt {
    amount: string;
    appId: null | string;
    callbackUrl: string;
    channelTitle: string;
    completionAdminId: null | string;
    completionReason: null | string;
    completionSource: null | PaymentCompletionSource;
    completionTime: null | string;
    createTime: string;
    errorMsg: null | string;
    id: string;
    initiatedAt: string;
    paymentChannelId: string;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    providerTransactionNo: null | string;
    status: 'COMPLETED' | 'FAILED' | 'IN_PROGRESS';
    transactionNo: string;
    updateTime: null | string;
  }

  export interface TransferChannelOption {
    id: string;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    title: string;
  }

  export interface TransferInitiation {
    providerTransactionNo: string;
    transactionNo: string;
  }

  export interface TransferOrderQueryResult {
    providerTransactionNo: string;
    queriedAt: string;
    status: TransferOrderStatus;
    transferAmount: string;
  }

  export interface WithdrawalQuery extends PageParams {
    amountMax?: string;
    amountMin?: string;
    appliedFrom?: string;
    appliedTo?: string;
    dialCode?: string;
    paidFrom?: string;
    paidTo?: string;
    phone?: string;
    reviewedFrom?: string;
    reviewedTo?: string;
    status?: WithdrawalStatus;
    transactionNo?: string;
  }

  export interface WithdrawalDetail extends WithdrawalRecord {
    transferAttempts: TransferAttempt[];
  }
}

export function getAdminWithdrawalPage(data: WithdrawalApi.WithdrawalQuery) {
  return requestClient.post<PageResult<WithdrawalApi.WithdrawalRecord>>(
    '/withdrawal-admin/page',
    data,
  );
}

export function getAdminWithdrawalPendingCount(signal: AbortSignal) {
  return requestClient.post<WithdrawalApi.WithdrawalPendingCount>(
    '/withdrawal-admin/pending-count',
    undefined,
    { showErrorMessage: false, signal },
  );
}

export function getAdminWithdrawalDetail(id: string) {
  return requestClient.post<WithdrawalApi.WithdrawalDetail>(
    `/withdrawal-admin/info/${encodeURIComponent(id)}`,
  );
}

export function getWithdrawalTransferChannels(id: string) {
  return requestClient.post<WithdrawalApi.TransferChannelOption[]>(
    `/withdrawal-admin/transfer-channels/${encodeURIComponent(id)}`,
  );
}

export function approveWithdrawal(id: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/approve/${encodeURIComponent(id)}`,
  );
}

export function rejectWithdrawal(id: string, reason: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/reject/${encodeURIComponent(id)}`,
    { reason },
  );
}

export function initiateWithdrawalTransfer(
  id: string,
  paymentChannelId: string,
) {
  return requestClient.post<WithdrawalApi.TransferInitiation>(
    `/withdrawal-admin/initiate-transfer/${encodeURIComponent(id)}`,
    { paymentChannelId },
  );
}

export function retryWithdrawalTransfer(
  id: string,
  expectedTransactionNo: string,
) {
  return requestClient.post<WithdrawalApi.TransferInitiation>(
    `/withdrawal-admin/retry-transfer/${encodeURIComponent(id)}`,
    { expectedTransactionNo },
  );
}

export function queryAdminWithdrawalTransferOrder(transactionNo: string) {
  return requestClient.post<WithdrawalApi.TransferOrderQueryResult>(
    `/withdrawal-admin/query-transfer-order/${encodeURIComponent(transactionNo)}`,
  );
}

export function confirmWithdrawalTransferAcknowledged(
  id: string,
  expectedTransactionNo: string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-acknowledged/${encodeURIComponent(id)}`,
    { expectedTransactionNo },
  );
}

export function confirmWithdrawalTransferSucceeded(
  id: string,
  expectedTransactionNo: string,
  reason: null | string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-succeeded/${encodeURIComponent(id)}`,
    { expectedTransactionNo, reason },
  );
}

export function confirmWithdrawalTransferFailed(
  id: string,
  expectedTransactionNo: string,
  reason: null | string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-failed/${encodeURIComponent(id)}`,
    { expectedTransactionNo, reason },
  );
}

export function terminateWithdrawalTransfer(id: string, reason: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/terminate-transfer/${encodeURIComponent(id)}`,
    { reason },
  );
}

export function updateWithdrawalRecipient(
  id: string,
  data: {
    accountHolder: string;
    accountNumber: string;
    paymentBankId: string;
    reason: null | string;
  },
) {
  return requestClient.post<null>(
    `/withdrawal-admin/recipient/${encodeURIComponent(id)}`,
    data,
  );
}

export function updateWithdrawalRemark(id: string, remark: null | string) {
  return requestClient.post<null>(
    `/withdrawal-admin/remark/${encodeURIComponent(id)}`,
    { remark },
  );
}
