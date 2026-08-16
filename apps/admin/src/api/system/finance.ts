import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace FinanceApi {
  export const DepositSources = ['PROVIDER', 'ADMIN'] as const;
  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;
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
  ] as const;
  export const WithdrawalStatuses = [
    'PENDING',
    'APPROVED',
    'REJECTED',
    'PAID',
  ] as const;

  export type DepositSource = (typeof DepositSources)[number];
  export type DepositStatus = (typeof DepositStatuses)[number];
  export type LedgerDirection = (typeof LedgerDirections)[number];
  export type LedgerType = (typeof LedgerTypes)[number];
  export type PaymentCallbackResult =
    | 'COMPLETED'
    | 'DUPLICATE'
    | 'ERROR'
    | 'REJECTED';
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];

  export interface DepositChannel {
    code: string;
    createTime: string;
    gateway: string;
    id: string;
    maxAmount: string;
    minAmount: string;
    name: string;
    status: boolean;
    title: string;
    updateTime?: string;
  }

  export type DepositChannelInput = Pick<
    DepositChannel,
    'code' | 'gateway' | 'maxAmount' | 'minAmount' | 'name' | 'status' | 'title'
  > & { secret?: string };

  export type DepositChannelDetail = DepositChannel & { secret: string };

  export interface DepositAmountOption {
    amount: string;
    createTime: string;
    gift: string;
    id: string;
    updateTime?: string;
  }

  export type DepositAmountOptionInput = Pick<
    DepositAmountOption,
    'amount' | 'gift'
  >;

  export interface Deposit {
    channelId: string;
    channelTitle: string;
    createTime: string;
    credit: string;
    customerId: string;
    dialCode: string;
    gift: string;
    id: string;
    nickname: string;
    paidTime?: string;
    phone: string;
    principal: string;
    source?: DepositSource;
    status: DepositStatus;
    txnId: string;
  }

  export interface DepositDetail {
    adminReason?: string;
    callbackUrl: string;
    code: string;
    gateway: string;
    payUrl?: string;
    redirectUrl: string;
    transactionStatus: 'CLOSED' | 'COMPLETED' | 'IN_PROGRESS';
  }

  export interface DepositQuery extends PageParams {
    channelId?: string;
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
    txnId?: string;
  }

  export interface CallbackLog {
    clientIp: string;
    createTime: string;
    httpStatus: number;
    id: string;
    message: string;
    result: PaymentCallbackResult;
    truncated: boolean;
    txnId: string;
  }

  export interface WithdrawalBank {
    code: string;
    id: string;
    name: string;
    status: boolean;
  }

  export type WithdrawalBankInput = Pick<
    WithdrawalBank,
    'code' | 'name' | 'status'
  >;

  export interface WithdrawalAmountOption {
    amount: string;
    createTime: string;
    id: string;
    updateTime?: string;
  }

  export interface Withdrawal {
    accountNumber: string;
    adminRemark?: string;
    amount: string;
    bankCode: string;
    bankName: string;
    createTime: string;
    customerId: string;
    dialCode: string;
    fee: string;
    holder: string;
    id: string;
    netAmount: string;
    nickname: string;
    paidTime?: string;
    phone: string;
    rejectionReason?: string;
    reviewTime?: string;
    status: WithdrawalStatus;
    withdrawalAccountId: string;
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
  }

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
    remark?: string;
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

export function getDepositChannels() {
  return requestClient.post<FinanceApi.DepositChannel[]>(
    '/deposit-channel/list',
  );
}

export function getDepositChannel(id: string) {
  return requestClient.post<FinanceApi.DepositChannelDetail>(
    `/deposit-channel/info/${encodeURIComponent(id)}`,
  );
}

export function createDepositChannel(data: FinanceApi.DepositChannelInput) {
  return requestClient.post<string>('/deposit-channel/create', data);
}

export function updateDepositChannel(
  id: string,
  data: FinanceApi.DepositChannelInput,
) {
  return requestClient.post<null>(
    `/deposit-channel/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function removeDepositChannel(id: string) {
  return requestClient.post<null>(
    `/deposit-channel/remove/${encodeURIComponent(id)}`,
  );
}

export function getDepositAmountOptions() {
  return requestClient.post<FinanceApi.DepositAmountOption[]>(
    '/deposit-amount-option/list',
  );
}

export function createDepositAmountOption(
  data: FinanceApi.DepositAmountOptionInput,
) {
  return requestClient.post<string>('/deposit-amount-option/create', data);
}

export function updateDepositAmountOption(
  id: string,
  data: FinanceApi.DepositAmountOptionInput,
) {
  return requestClient.post<null>(
    `/deposit-amount-option/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function removeDepositAmountOption(id: string) {
  return requestClient.post<null>(
    `/deposit-amount-option/remove/${encodeURIComponent(id)}`,
  );
}

export function getAdminDepositPage(data: FinanceApi.DepositQuery) {
  return requestClient.post<PageResult<FinanceApi.Deposit>>(
    '/deposit-admin/page',
    data,
  );
}

export function getAdminDepositDetail(txnId: string) {
  return requestClient.post<FinanceApi.DepositDetail>(
    `/deposit-admin/info/${encodeURIComponent(txnId)}`,
  );
}

export function completeAdminDeposit(txnId: string, reason: string) {
  return requestClient.post<null>(
    `/deposit-admin/complete/${encodeURIComponent(txnId)}`,
    { reason },
  );
}

export function getCallbackLogPage(data: PageParams & { txnId?: string }) {
  return requestClient.post<PageResult<FinanceApi.CallbackLog>>(
    '/payment-callback-log/page',
    data,
  );
}

export function getCallbackPayload(id: string) {
  return requestClient.post<{
    id: string;
    rawBody: string;
    truncated: boolean;
  }>(`/payment-callback-log/payload/${encodeURIComponent(id)}`);
}

export function getWithdrawalBanks() {
  return requestClient.post<FinanceApi.WithdrawalBank[]>(
    '/withdrawal-bank/list',
  );
}

export function createWithdrawalBank(data: FinanceApi.WithdrawalBankInput) {
  return requestClient.post<string>('/withdrawal-bank/create', data);
}

export function updateWithdrawalBank(
  id: string,
  data: FinanceApi.WithdrawalBankInput,
) {
  return requestClient.post<null>(
    `/withdrawal-bank/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function removeWithdrawalBank(id: string) {
  return requestClient.post<null>(
    `/withdrawal-bank/remove/${encodeURIComponent(id)}`,
  );
}

export function getWithdrawalAmountOptions() {
  return requestClient.post<FinanceApi.WithdrawalAmountOption[]>(
    '/withdrawal-amount-option/list',
  );
}

export function createWithdrawalAmountOption(amount: string) {
  return requestClient.post<string>('/withdrawal-amount-option/create', {
    amount,
  });
}

export function updateWithdrawalAmountOption(id: string, amount: string) {
  return requestClient.post<null>(
    `/withdrawal-amount-option/update/${encodeURIComponent(id)}`,
    { amount },
  );
}

export function removeWithdrawalAmountOption(id: string) {
  return requestClient.post<null>(
    `/withdrawal-amount-option/remove/${encodeURIComponent(id)}`,
  );
}

export function getAdminWithdrawalPage(data: FinanceApi.WithdrawalQuery) {
  return requestClient.post<PageResult<FinanceApi.Withdrawal>>(
    '/withdrawal-admin/page',
    data,
  );
}

export function getAdminWithdrawalDetail(id: string) {
  return requestClient.post<FinanceApi.Withdrawal>(
    `/withdrawal-admin/info/${encodeURIComponent(id)}`,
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

export function markWithdrawalPaid(id: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/paid/${encodeURIComponent(id)}`,
  );
}

export function markWithdrawalsPaid(ids: string[]) {
  return requestClient.post<null>('/withdrawal-admin/paid/batch', { ids });
}

export function updateWithdrawalRemark(id: string, remark: null | string) {
  return requestClient.post<null>(
    `/withdrawal-admin/remark/${encodeURIComponent(id)}`,
    { remark },
  );
}

export function getAdminLedgerPage(data: FinanceApi.LedgerQuery) {
  return requestClient.post<PageResult<FinanceApi.LedgerEntry>>(
    '/customer-ledger-admin/page',
    data,
  );
}
