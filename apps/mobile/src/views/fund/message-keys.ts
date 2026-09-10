import type { FinanceApi } from '#/api/core';

const depositStatusMessageKeys = {
  CANCELLED: 'deposit.record.statuses.CANCELLED',
  PAID: 'deposit.record.statuses.PAID',
  PENDING: 'deposit.record.statuses.PENDING',
} as const satisfies Record<FinanceApi.DepositStatus, string>;

const withdrawalStatusMessageKeys = {
  APPROVED: 'withdraw.record.statusGroups.processing',
  PAID: 'withdraw.record.statuses.PAID',
  PENDING: 'withdraw.record.statusGroups.processing',
  REJECTED: 'withdraw.record.statuses.REJECTED',
  TRANSFER_FAILED: 'withdraw.record.statuses.TRANSFER_FAILED',
  TRANSFER_INITIATING: 'withdraw.record.statusGroups.processing',
  TRANSFER_RETRY_PENDING: 'withdraw.record.statusGroups.processing',
  TRANSFERRING: 'withdraw.record.statusGroups.processing',
} as const satisfies Record<FinanceApi.WithdrawalStatus, string>;

const ledgerTypeMessageKeys = {
  COMPANY_REWARD: 'ledger.types.COMPANY_REWARD',
  DEPOSIT: 'ledger.types.DEPOSIT',
  DEPOSIT_GIFT: 'ledger.types.DEPOSIT_GIFT',
  PENALTY: 'ledger.types.PENALTY',
  PRODUCT_EARNING_TRANSFER: 'ledger.types.PRODUCT_EARNING_TRANSFER',
  PRODUCT_PURCHASE: 'ledger.types.PRODUCT_PURCHASE',
  REFERRAL_LEVEL_REWARD: 'ledger.types.REFERRAL_LEVEL_REWARD',
  REFERRAL_TIER_REWARD: 'ledger.types.REFERRAL_TIER_REWARD',
  REGISTRATION_GIFT: 'ledger.types.REGISTRATION_GIFT',
  WITHDRAWAL_HOLD: 'ledger.types.WITHDRAWAL_HOLD',
  WITHDRAWAL_RELEASE: 'ledger.types.WITHDRAWAL_RELEASE',
  WORK_EARNING: 'ledger.types.WORK_EARNING',
} as const satisfies Record<FinanceApi.LedgerType, string>;

export {
  depositStatusMessageKeys,
  ledgerTypeMessageKeys,
  withdrawalStatusMessageKeys,
};
