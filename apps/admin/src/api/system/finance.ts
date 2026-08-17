import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace FinanceApi {
  export const DepositSources = ['PROVIDER', 'ADMIN'] as const;
  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;
  export const PaymentProviders = ['nekpay'] as const;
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
    'TRANSFERRING',
    'REJECTED',
    'PAID',
    'TRANSFER_FAILED',
  ] as const;

  export type DepositSource = (typeof DepositSources)[number];
  export type DepositStatus = (typeof DepositStatuses)[number];
  export type LedgerDirection = (typeof LedgerDirections)[number];
  export type LedgerType = (typeof LedgerTypes)[number];
  export type PaymentProvider = (typeof PaymentProviders)[number];
  export type ProviderCallbackLogResult =
    | 'APPLIED'
    | 'DUPLICATE'
    | 'INVALID'
    | 'OUTCOME_CONFLICT'
    | 'PROCESSING_FAILED';
  export type TransferInitiationStatus = 'ACCEPTED' | 'UNCERTAIN';
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];

  export interface PaymentChannel {
    collectionEndpoint: string;
    enabled: boolean;
    id: string;
    mchId: string;
    provider: PaymentProvider;
    providerChannelCode: string;
    title: string;
    transferEndpoint: string;
  }

  export type PaymentChannelInput = Omit<PaymentChannel, 'id'> & {
    collectionSecret?: string;
    transferSecret?: string;
  };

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
    channelTitle: string;
    createTime: string;
    credit: string;
    customerId: string;
    dialCode: string;
    gift: string;
    id: string;
    nickname: string;
    paymentChannelId: string;
    paidTime?: string;
    phone: string;
    principal: string;
    source?: DepositSource;
    status: DepositStatus;
    transactionNo: string;
  }

  export interface DepositDetail {
    callbackUrl: string;
    checkoutUrl?: string;
    collectionRedirectUrl: string;
    completionReason?: string;
    endpoint: string;
    mchId: string;
    provider: PaymentProvider;
    providerChannelCode: string;
    providerTransactionNo?: string;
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

  export interface ProviderCallbackLog {
    clientIp: string;
    contentType?: string;
    createTime: string;
    httpStatus: number;
    id: string;
    message: string;
    result: ProviderCallbackLogResult;
    truncated: boolean;
    transactionNo: string;
  }

  export interface PaymentBank {
    bankCode: string;
    enabled: boolean;
    id: string;
    name: string;
    provider: PaymentProvider;
    providerChannelCode: string;
  }

  export type PaymentBankInput = Omit<PaymentBank, 'id'>;

  export interface WithdrawalAmountOption {
    amount: string;
    createTime: string;
    id: string;
    updateTime?: string;
  }

  export interface Withdrawal {
    accountHolder: string;
    accountNumber: string;
    amount: string;
    bankCode: string;
    bankName: string;
    createTime: string;
    customerId: string;
    dialCode: string;
    errorMsg?: string;
    fee: string;
    id: string;
    netAmount: string;
    nickname: string;
    paidTime?: string;
    phone: string;
    provider: PaymentProvider;
    providerChannelCode: string;
    rejectionReason?: string;
    remark?: string;
    reviewTime?: string;
    status: WithdrawalStatus;
  }

  export interface TransferInitiation {
    errorMessage?: string;
    status: TransferInitiationStatus;
    transactionNo: string;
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

export function getPaymentChannels() {
  return requestClient.post<FinanceApi.PaymentChannel[]>(
    '/payment-channel/list',
  );
}

export function getPaymentChannel(id: string) {
  return requestClient.post<FinanceApi.PaymentChannel>(
    `/payment-channel/info/${encodeURIComponent(id)}`,
  );
}

export function createPaymentChannel(data: FinanceApi.PaymentChannelInput) {
  return requestClient.post<string>('/payment-channel/create', data);
}

export function updatePaymentChannel(
  id: string,
  data: FinanceApi.PaymentChannelInput,
) {
  return requestClient.post<null>(
    `/payment-channel/update/${encodeURIComponent(id)}`,
    data,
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

export function getAdminDepositDetail(transactionNo: string) {
  return requestClient.post<FinanceApi.DepositDetail>(
    `/deposit-admin/info/${encodeURIComponent(transactionNo)}`,
  );
}

export function completeAdminDeposit(transactionNo: string, reason: string) {
  return requestClient.post<null>(
    `/deposit-admin/complete/${encodeURIComponent(transactionNo)}`,
    { reason },
  );
}

export function getProviderCallbackLogPage(
  data: PageParams & { transactionNo?: string },
) {
  return requestClient.post<PageResult<FinanceApi.ProviderCallbackLog>>(
    '/provider-callback-log/page',
    data,
  );
}

export function getProviderCallbackPayload(id: string) {
  return requestClient.post<{
    contentType?: string;
    id: string;
    payload: string;
    truncated: boolean;
  }>(`/provider-callback-log/payload/${encodeURIComponent(id)}`);
}

export function getPaymentBanks() {
  return requestClient.post<FinanceApi.PaymentBank[]>('/payment-bank/list');
}

export function createPaymentBank(data: FinanceApi.PaymentBankInput) {
  return requestClient.post<string>('/payment-bank/create', data);
}

export function updatePaymentBank(
  id: string,
  data: FinanceApi.PaymentBankInput,
) {
  return requestClient.post<null>(
    `/payment-bank/update/${encodeURIComponent(id)}`,
    data,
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

export function initiateWithdrawalTransfer(id: string) {
  return requestClient.post<FinanceApi.TransferInitiation>(
    `/withdrawal-admin/initiate-transfer/${encodeURIComponent(id)}`,
  );
}

export function confirmWithdrawalTransferSucceeded(id: string, reason: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-succeeded/${encodeURIComponent(id)}`,
    { reason },
  );
}

export function confirmWithdrawalTransferFailed(id: string, reason: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-failed/${encodeURIComponent(id)}`,
    { reason },
  );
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
