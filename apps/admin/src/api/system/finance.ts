import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

const FINANCE_LONG_OPERATION_TIMEOUT_MS = 130_000;

export namespace FinanceApi {
  export const DepositSources = ['PROVIDER', 'ADMIN'] as const;
  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;
  export const PaymentTransactionTypes = ['DEPOSIT', 'WITHDRAWAL'] as const;
  export const PaymentTransactionStatuses = [
    'IN_PROGRESS',
    'COMPLETED',
    'FAILED',
    'CLOSED',
  ] as const;
  export const PaymentOperations = ['COLLECTION', 'TRANSFER'] as const;
  export const PaymentProviders = [
    'nekpay',
    'watchpay',
    'suppay',
    'shpay',
    'kakapay',
    'xingqiupay',
    'dxpay',
    'allpay',
  ] as const;
  export const LedgerDirections = ['INCOME', 'EXPENSE'] as const;
  export const LedgerTypes = [
    'COMPANY_REWARD',
    'LOTTERY_REWARD',
    'CASH_BONUS',
    'DEPOSIT',
    'DEPOSIT_GIFT',
    'WITHDRAWAL_HOLD',
    'WITHDRAWAL_RELEASE',
    'PENALTY',
    'REGISTRATION_GIFT',
    'WORK_EARNING',
    'REFERRAL_LEVEL_REWARD',
    'REFERRAL_TIER_REWARD',
    'COMPUTE_WALLET_IN',
    'COMPUTE_WALLET_OUT',
    'PRODUCT_PURCHASE',
    'PRODUCT_EARNING_TRANSFER',
  ] as const;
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

  export type DepositSource = (typeof DepositSources)[number];
  export type DepositStatus = (typeof DepositStatuses)[number];
  export type LedgerDirection = (typeof LedgerDirections)[number];
  export type LedgerType = (typeof LedgerTypes)[number];
  export type PaymentProvider = (typeof PaymentProviders)[number];
  export type PaymentCompletionSource = 'ADMIN' | 'PROVIDER';
  export type PaymentOperation = (typeof PaymentOperations)[number];
  export type PaymentTransactionStatus =
    (typeof PaymentTransactionStatuses)[number];
  export type PaymentTransactionType = (typeof PaymentTransactionTypes)[number];
  export type ProviderCallbackLogResult =
    | 'APPLIED'
    | 'CONFLICT'
    | 'DUPLICATE'
    | 'INVALID'
    | 'PROCESSING_FAILED'
    | 'RECORDED';
  export type PaymentSubTransactionType = 'INITIAL' | 'REPEAT';
  export type PaymentSubTransactionOutcome = 'FAILED' | 'SUCCEEDED';
  export type CollectionOrderStatus = 'FAILED' | 'SUCCEEDED' | 'UNPAID';
  export type TransferOrderStatus =
    | 'ACCEPTED'
    | 'FAILED'
    | 'PROCESSING'
    | 'REJECTED'
    | 'SUCCEEDED';
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];

  export interface PaymentChannel {
    availableBalance: null | string;

    enabled: boolean;
    id: string;
    mchId: string;
    appId: null | string;
    priority: number;
    provider: PaymentProvider;
    collectionChannelCode: null | string;
    transferChannelCode: null | string;
    title: string;
  }

  export type PaymentChannelInput = Omit<
    PaymentChannel,
    | 'appId'
    | 'availableBalance'
    | 'collectionChannelCode'
    | 'id'
    | 'transferChannelCode'
  > & {
    appId?: null | string;
    bankListQuerySecret?: string;
    collectionChannelCode?: null | string;
    collectionOrderQuerySecret?: string;
    collectionSecret?: string;
    mchBalanceQuerySecret?: string;
    transferChannelCode?: null | string;
    transferOrderQuerySecret?: string;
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
    paidTime?: string;
    paidAmount: string;
    phone: string;
    principal: string;
    provider: PaymentProvider;
    providerChannelCode: null | string;
    source?: DepositSource;
    status: DepositStatus;
    transactionNo: string;
  }

  export interface DepositDetail {
    callbackUrl: string;
    checkoutUrl?: string;
    collectionRedirectUrl: string;
    completionReason?: string;
    paymentTransactionId: string;
    provider: PaymentProvider;
    providerChannelCode: null | string;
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
    amount?: string;
    contentType?: string;
    createTime: string;
    httpStatus: number;
    id: string;
    message: string;
    paymentSubTransactionId?: string;
    paymentNo?: string;
    paymentType?: PaymentSubTransactionType;
    outcome?: PaymentSubTransactionOutcome;
    result: ProviderCallbackLogResult;
    truncated: boolean;
    transactionNo: string;
  }

  export interface PaymentProviderBankCode {
    bankCode: string;
    provider: PaymentProvider;
  }

  export interface PaymentBank {
    enabled: boolean;
    id: string;
    name: string;
    providerBankCodes: PaymentProviderBankCode[];
    symbol: string;
  }

  export interface PaymentBankQuery extends PageParams {
    enabled?: boolean;
    bankCode?: string;
    name?: string;
    provider?: PaymentProvider;
    symbol?: string;
  }

  export type PaymentBankInput = Pick<PaymentBank, 'enabled' | 'name'> & {
    providerBankCodes: PaymentProviderBankCode[];
  };

  export interface PaymentBankImport {
    mode: 'normal' | 'overwrite';
    banks: { bankCode: string; name: string }[];
    provider: PaymentProvider;
  }

  export interface PaymentBankImportResult {
    createdCount: number;
    mergedCount: number;
    unchangedCount: number;
  }

  export interface WithdrawalAmountOption {
    amount: string;
    createTime: string;
    id: string;
    updateTime?: string;
  }

  export interface WithdrawalPendingCount {
    count: string;
  }

  export interface Withdrawal {
    accountHolder: string;
    accountNumber: string;
    recipientDialCode: null | string;
    recipientPhone: null | string;
    amount: string;
    bankName: string;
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
    transferChannelAvailable: boolean;
    transferAttempts?: TransferAttempt[];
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

  export interface TransferInitiation {
    providerTransactionNo: string;
    transactionNo: string;
  }

  export interface CollectionOrderQueryResult {
    originalAmount: string;
    paidAmount: string;
    providerTransactionNo: null | string;
    queriedAt: string;
    status: CollectionOrderStatus;
  }

  export interface TransferOrderQueryResult {
    providerTransactionNo: string;
    queriedAt: string;
    status: TransferOrderStatus;
    transferAmount: string;
  }

  export interface MchBalanceQueryResult {
    availableAmount: string;
    frozenAmount: null | string;
    queriedAt: string;
    totalAmount: null | string;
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

export function queryPaymentChannelMchBalance(id: string) {
  return requestClient.post<FinanceApi.MchBalanceQueryResult>(
    `/payment-channel/query-mch-balance/${encodeURIComponent(id)}`,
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

export function completeAdminDeposit(
  transactionNo: string,
  amount: string,
  reason: string,
) {
  return requestClient.post<null>(
    `/deposit-admin/complete/${encodeURIComponent(transactionNo)}`,
    { amount, reason },
  );
}

export function queryAdminDepositOrder(transactionNo: string) {
  return requestClient.post<FinanceApi.CollectionOrderQueryResult>(
    `/deposit-admin/query-order/${encodeURIComponent(transactionNo)}`,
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

export function getPaymentBankPage(data: FinanceApi.PaymentBankQuery) {
  return requestClient.post<PageResult<FinanceApi.PaymentBank>>(
    '/payment-bank/page',
    data,
  );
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

export function synchronizePaymentBanks() {
  return requestClient.post<{ failedCount: number; succeededCount: number }>(
    '/payment-bank/synchronize',
    undefined,
    { timeout: 0 },
  );
}

export function importPaymentBanks(data: FinanceApi.PaymentBankImport) {
  return requestClient.post<FinanceApi.PaymentBankImportResult>(
    '/payment-bank/import',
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

export function getAdminWithdrawalPendingCount(signal: AbortSignal) {
  return requestClient.post<FinanceApi.WithdrawalPendingCount>(
    '/withdrawal-admin/pending-count',
    undefined,
    { showErrorMessage: false, signal },
  );
}

export function getAdminWithdrawalDetail(id: string, showErrorMessage = true) {
  if (showErrorMessage) {
    return requestClient.post<FinanceApi.Withdrawal>(
      `/withdrawal-admin/info/${encodeURIComponent(id)}`,
    );
  }
  return requestClient.post<FinanceApi.Withdrawal>(
    `/withdrawal-admin/info/${encodeURIComponent(id)}`,
    undefined,
    { showErrorMessage },
  );
}

export function getWithdrawalTransferChannels(
  id: string,
  showErrorMessage = true,
) {
  if (showErrorMessage) {
    return requestClient.post<FinanceApi.TransferChannelOption[]>(
      `/withdrawal-admin/transfer-channels/${encodeURIComponent(id)}`,
    );
  }
  return requestClient.post<FinanceApi.TransferChannelOption[]>(
    `/withdrawal-admin/transfer-channels/${encodeURIComponent(id)}`,
    undefined,
    { showErrorMessage },
  );
}

export function approveWithdrawal(id: string, showErrorMessage = true) {
  if (showErrorMessage) {
    return requestClient.post<null>(
      `/withdrawal-admin/approve/${encodeURIComponent(id)}`,
    );
  }
  return requestClient.post<null>(
    `/withdrawal-admin/approve/${encodeURIComponent(id)}`,
    undefined,
    { showErrorMessage },
  );
}

export function rejectWithdrawal(
  id: string,
  reason: null | string,
  showErrorMessage = true,
) {
  if (showErrorMessage) {
    return requestClient.post<null>(
      `/withdrawal-admin/reject/${encodeURIComponent(id)}`,
      { reason },
    );
  }
  return requestClient.post<null>(
    `/withdrawal-admin/reject/${encodeURIComponent(id)}`,
    { reason },
    { showErrorMessage },
  );
}

export function initiateWithdrawalTransfer(
  id: string,
  paymentChannelId: string,
  showErrorMessage = true,
) {
  return requestClient.post<FinanceApi.TransferInitiation>(
    `/withdrawal-admin/initiate-transfer/${encodeURIComponent(id)}`,
    { paymentChannelId },
    {
      showErrorMessage,
      timeout: FINANCE_LONG_OPERATION_TIMEOUT_MS,
    },
  );
}

export function retryWithdrawalTransfer(id: string) {
  return requestClient.post<FinanceApi.TransferInitiation>(
    `/withdrawal-admin/retry-transfer/${encodeURIComponent(id)}`,
    undefined,
    { timeout: FINANCE_LONG_OPERATION_TIMEOUT_MS },
  );
}

export function queryAdminWithdrawalTransferOrder(transactionNo: string) {
  return requestClient.post<FinanceApi.TransferOrderQueryResult>(
    `/withdrawal-admin/query-transfer-order/${encodeURIComponent(transactionNo)}`,
    undefined,
    { timeout: FINANCE_LONG_OPERATION_TIMEOUT_MS },
  );
}

export function confirmWithdrawalTransferAcknowledged(
  id: string,
  reason: string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-acknowledged/${encodeURIComponent(id)}`,
    { reason },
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
    dialCode: string;
    paymentBankId: string;
    phone: string;
    reason: string;
  },
) {
  return requestClient.post<null>(
    `/withdrawal-admin/recipient/${encodeURIComponent(id)}`,
    data,
  );
}

export function getPaymentTransactionPage(
  data: FinanceApi.PaymentTransactionQuery,
) {
  return requestClient.post<PageResult<FinanceApi.PaymentTransaction>>(
    '/payment-transaction/page',
    data,
  );
}

export function getPaymentTransactionData(id: string) {
  return requestClient.post<FinanceApi.PaymentTransactionData>(
    `/payment-transaction/data/${encodeURIComponent(id)}`,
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
