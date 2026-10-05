import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';
export interface ComputeWalletRecord {
  id: string;
  customerId: string;
  dialCode: string;
  phone: string;
  type: 'EARNING' | 'TRANSFER_IN' | 'TRANSFER_OUT';
  amount: string;
  balanceBefore: string;
  balanceAfter: string;
  settlementDate: null | string;
  settlementBalance: null | string;
  earningRate: null | string;
  createTime: string;
}
export interface ComputeWalletQuery extends PageParams {
  dialCode?: string;
  phone?: string;
  type?: ComputeWalletRecord['type'];
  createdFrom?: string;
  createdTo?: string;
}
export function getComputeWalletRecords(params: ComputeWalletQuery) {
  return requestClient.post<PageResult<ComputeWalletRecord>>(
    '/compute-wallet-admin/page',
    params,
  );
}
