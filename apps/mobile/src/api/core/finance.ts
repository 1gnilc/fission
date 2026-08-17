import type { PageResult } from './customer';

import { requestClient } from '#/api/request';

export namespace FinanceApi {
  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;
  export const WithdrawalStatuses = [
    'PENDING',
    'APPROVED',
    'TRANSFERRING',
    'REJECTED',
    'PAID',
    'TRANSFER_FAILED',
  ] as const;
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

  export type DepositStatus = (typeof DepositStatuses)[number];
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];
  export type LedgerDirection = (typeof LedgerDirections)[number];
  export type LedgerType = (typeof LedgerTypes)[number];

  export interface PaymentChannel {
    id: string;
    title: string;
  }

  export interface DepositAmount {
    amount: string;
    channels: PaymentChannel[];
    gift: string;
  }

  export interface DepositCatalog {
    amounts: DepositAmount[];
  }

  export interface Deposit {
    canContinue: boolean;
    channelTitle: string;
    createTime: string;
    credit: string;
    gift: string;
    paidTime?: string;
    principal: string;
    status: DepositStatus;
    transactionNo: string;
  }

  export interface DepositInitiation {
    checkoutUrl?: string;
    status: DepositStatus;
    transactionNo: string;
  }

  export interface PaymentBank {
    bankCode: string;
    enabled: boolean;
    id: string;
    name: string;
    provider: 'nekpay';
    providerChannelCode: string;
  }

  export interface WithdrawalAccount {
    accountHolder: string;
    accountNumber: string;
    available: boolean;
    bankCode: string;
    bankName: string;
    id: string;
    paymentBankId: string;
    provider: 'nekpay';
    providerChannelCode: string;
  }

  export interface WithdrawalConfig {
    amounts: string[];
    feeRate: string;
    maxAmount: string;
    minAmount: string;
    processingEnd: string;
    processingStart: string;
  }

  export interface Withdrawal {
    accountHolder: string;
    accountNumber: string;
    amount: string;
    bankCode: string;
    bankName: string;
    createTime: string;
    fee: string;
    id: string;
    netAmount: string;
    paidTime?: string;
    provider: 'nekpay';
    providerChannelCode: string;
    rejectionReason?: string;
    reviewTime?: string;
    status: WithdrawalStatus;
  }

  export interface LedgerEntry {
    amount: string;
    balanceAfter: string;
    balanceBefore: string;
    createTime: string;
    direction: LedgerDirection;
    type: LedgerType;
  }

  export interface LedgerQuery {
    currentPage: number;
    direction?: LedgerDirection;
    pageSize: number;
    type?: LedgerType;
  }
}

export function getDepositCatalog() {
  return requestClient.post<FinanceApi.DepositCatalog>('/deposit/catalog');
}

export function initiateDeposit(data: {
  amount: string;
  paymentChannelId: string;
  redirectUrl: string;
}) {
  return requestClient.post<FinanceApi.DepositInitiation>(
    '/deposit/initiate',
    data,
  );
}

export function getDepositPage(
  currentPage: number,
  pageSize: number,
  status?: FinanceApi.DepositStatus,
) {
  return requestClient.post<PageResult<FinanceApi.Deposit>>('/deposit/page', {
    currentPage,
    pageSize,
    status,
  });
}

export function getDeposit(transactionNo: string) {
  return requestClient.post<FinanceApi.Deposit>(
    `/deposit/info/${encodeURIComponent(transactionNo)}`,
  );
}

export function continueDeposit(transactionNo: string) {
  return requestClient.post<{ checkoutUrl: string }>(
    `/deposit/continue/${encodeURIComponent(transactionNo)}`,
  );
}

export function getPaymentBanks() {
  return requestClient.post<FinanceApi.PaymentBank[]>('/payment-bank/enabled');
}

export function getWithdrawalAccounts() {
  return requestClient.post<FinanceApi.WithdrawalAccount[]>(
    '/withdrawal-account/list',
  );
}

type WithdrawalAccountInput = Pick<
  FinanceApi.WithdrawalAccount,
  'accountHolder' | 'accountNumber' | 'paymentBankId'
> & { paymentPassword: string };

export function createWithdrawalAccount(data: WithdrawalAccountInput) {
  return requestClient.post<string>('/withdrawal-account/create', data);
}

export function updateWithdrawalAccount(
  id: string,
  data: WithdrawalAccountInput,
) {
  return requestClient.post<null>(
    `/withdrawal-account/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function removeWithdrawalAccount(id: string, paymentPassword: string) {
  return requestClient.post<null>(
    `/withdrawal-account/remove/${encodeURIComponent(id)}`,
    { paymentPassword },
  );
}

export function getWithdrawalConfig() {
  return requestClient.post<FinanceApi.WithdrawalConfig>('/withdrawal/config');
}

export function submitWithdrawal(data: {
  accountId: string;
  amount: string;
  paymentPassword: string;
}) {
  return requestClient.post<FinanceApi.Withdrawal>('/withdrawal/submit', data);
}

export function getWithdrawalPage(
  currentPage: number,
  pageSize: number,
  status?: FinanceApi.WithdrawalStatus,
) {
  return requestClient.post<PageResult<FinanceApi.Withdrawal>>(
    '/withdrawal/page',
    { currentPage, pageSize, status },
  );
}

export function getWithdrawal(id: string) {
  return requestClient.post<FinanceApi.Withdrawal>(
    `/withdrawal/info/${encodeURIComponent(id)}`,
  );
}

export function getCustomerLedgerPage(data: FinanceApi.LedgerQuery) {
  return requestClient.post<PageResult<FinanceApi.LedgerEntry>>(
    '/customer-ledger/page',
    data,
  );
}
