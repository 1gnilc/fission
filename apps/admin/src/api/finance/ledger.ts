import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace LedgerApi {
  export const LedgerDirections = ['INCOME', 'EXPENSE'] as const;

  export const LedgerTypes = [
    'COMPANY_REWARD',
    'DEPOSIT',
    'DEPOSIT_GIFT',
    'WITHDRAWAL_HOLD',
    'WITHDRAWAL_RELEASE',
    'PENALTY',
    'REGISTRATION_GIFT',
    'WORK_EARNING',
    'REFERRAL_LEVEL_REWARD',
    'REFERRAL_TIER_REWARD',
    'PRODUCT_PURCHASE',
    'PRODUCT_EARNING_TRANSFER',
  ] as const;

  export type LedgerDirection = (typeof LedgerDirections)[number];

  export type LedgerType = (typeof LedgerTypes)[number];

  export interface LedgerEntry {
    amount: string;
    balanceAfter: string;
    balanceBefore: string;
    createTime: string;
    customerId: string;
    dialCode: string;
    direction: LedgerDirection;
    id: string;
    nickname: string;
    phone: string;
    ref: string;
    remark: null | string;
    type: LedgerType;
  }

  export interface LedgerQuery extends PageParams {
    amountMax?: string;
    amountMin?: string;
    createdFrom?: string;
    createdTo?: string;
    dialCode?: string;
    direction?: LedgerDirection;
    phone?: string;
    ref?: string;
    type?: LedgerType;
  }
}

export function getAdminLedgerPage(data: LedgerApi.LedgerQuery) {
  return requestClient.post<PageResult<LedgerApi.LedgerEntry>>(
    '/customer-ledger-admin/page',
    data,
  );
}
