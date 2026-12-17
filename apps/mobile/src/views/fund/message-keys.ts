import type { FinanceApi } from '#/api/core';

const depositStatusMessageKeys = {
  CANCELLED: 'ledger.statuses.CANCELLED',
  PAID: 'ledger.statuses.PAID',
  PENDING: 'ledger.statuses.PENDING',
} as const satisfies Record<FinanceApi.DepositStatus, string>;

const withdrawalStatusMessageKeys = {
  APPROVED: 'ledger.statusGroups.processing',
  PAID: 'ledger.statuses.PAID',
  PENDING: 'ledger.statusGroups.processing',
  REJECTED: 'ledger.statuses.REJECTED',
  TRANSFER_FAILED: 'ledger.statuses.TRANSFER_FAILED',
  TRANSFER_INITIATING: 'ledger.statusGroups.processing',
  TRANSFER_RETRY_PENDING: 'ledger.statusGroups.processing',
  TRANSFERRING: 'ledger.statusGroups.processing',
} as const satisfies Record<FinanceApi.WithdrawalStatus, string>;

const ledgerTypeMessageKeys = {
  CASH_BONUS: 'ledger.types.CASH_BONUS',
  COMPANY_REWARD: 'ledger.types.COMPANY_REWARD',
  LOTTERY_REWARD: 'ledger.types.LOTTERY_REWARD',
  DEPOSIT: 'ledger.types.DEPOSIT',
  DEPOSIT_GIFT: 'ledger.types.DEPOSIT_GIFT',
  PENALTY: 'ledger.types.PENALTY',
  PRODUCT_EARNING_TRANSFER: 'ledger.types.PRODUCT_EARNING_TRANSFER',
  COMPUTE_WALLET_IN: 'ledger.types.COMPUTE_WALLET_IN',
  COMPUTE_WALLET_OUT: 'ledger.types.COMPUTE_WALLET_OUT',
  PRODUCT_PURCHASE: 'ledger.types.PRODUCT_PURCHASE',
  REFERRAL_LEVEL_REWARD: 'ledger.types.REFERRAL_LEVEL_REWARD',
  REFERRAL_TIER_REWARD: 'ledger.types.REFERRAL_TIER_REWARD',
  REGISTRATION_GIFT: 'ledger.types.REGISTRATION_GIFT',
  WITHDRAWAL_HOLD: 'ledger.types.WITHDRAWAL_HOLD',
  WITHDRAWAL_RELEASE: 'ledger.types.WITHDRAWAL_RELEASE',
  WORK_EARNING: 'ledger.types.WORK_EARNING',
} as const satisfies Record<FinanceApi.LedgerType, string>;

const financeRecordDetailMessageKeys = {
  deposit: 'ledger.details.deposit',
  withdrawal: 'ledger.details.withdrawal',
} as const;

export {
  depositStatusMessageKeys,
  financeRecordDetailMessageKeys,
  ledgerTypeMessageKeys,
  withdrawalStatusMessageKeys,
};
