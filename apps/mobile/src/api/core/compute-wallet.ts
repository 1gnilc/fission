import type { PageResult } from './customer';

import { requestClient } from '#/api/request';
export interface ComputeWallet {
  balance: string;
  earningTotal: string;
  dailyEarningRate: string;
  earningTiers: ComputeWalletEarningTier[];
  currentTierMinimumBalance: null | string;
  timeZone: string;
}
export interface ComputeWalletEarningTier {
  minimumBalance: string;
  dailyEarningRate: string;
}
export type ComputeWalletRecordType =
  | 'EARNING'
  | 'TRANSFER_IN'
  | 'TRANSFER_OUT';
export interface ComputeWalletRecord {
  id: string;
  type: ComputeWalletRecordType;
  amount: string;
  balanceBefore: string;
  balanceAfter: string;
  settlementDate: null | string;
  settlementBalance: null | string;
  earningRate: null | string;
  createTime: string;
}
export function getComputeWallet() {
  return requestClient.post<ComputeWallet>('/compute-wallet/summary');
}
export function getComputeWalletRecords(params: {
  currentPage: number;
  pageSize: number;
  type?: ComputeWalletRecordType;
}) {
  return requestClient.post<PageResult<ComputeWalletRecord>>(
    '/compute-wallet/records',
    params,
  );
}
export function storeInComputeWallet(data: {
  amount: string;
  paymentPassword: string;
}) {
  return requestClient.post<null>('/compute-wallet/store', data);
}
export function takeOutComputeWallet(data: {
  amount: string;
  paymentPassword: string;
}) {
  return requestClient.post<null>('/compute-wallet/take-out', data);
}
