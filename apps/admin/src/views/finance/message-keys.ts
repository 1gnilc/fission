import type {
  DepositApi,
  LedgerApi,
  PaymentTransactionApi,
  ProviderCallbackLogApi,
  WithdrawalApi,
} from '#/api/finance';
import type { SettingApi } from '#/api/setting';

export const referralTierMessageKeys = {
  DIAMOND: 'referralTiers.DIAMOND',
  GOLD: 'referralTiers.GOLD',
  PLATINUM: 'referralTiers.PLATINUM',
  REGULAR: 'referralTiers.REGULAR',
} satisfies Record<SettingApi.ReferralTier, string>;

export const ledgerDirectionMessageKeys = {
  EXPENSE: 'finance.ledgerDirections.EXPENSE',
  INCOME: 'finance.ledgerDirections.INCOME',
} satisfies Record<LedgerApi.LedgerDirection, string>;

export const ledgerTypeMessageKeys = {
  COMPANY_REWARD: 'finance.ledgerTypes.COMPANY_REWARD',
  DEPOSIT: 'finance.ledgerTypes.DEPOSIT',
  DEPOSIT_GIFT: 'finance.ledgerTypes.DEPOSIT_GIFT',
  PENALTY: 'finance.ledgerTypes.PENALTY',
  PRODUCT_EARNING_TRANSFER: 'finance.ledgerTypes.PRODUCT_EARNING_TRANSFER',
  PRODUCT_PURCHASE: 'finance.ledgerTypes.PRODUCT_PURCHASE',
  REFERRAL_LEVEL_REWARD: 'finance.ledgerTypes.REFERRAL_LEVEL_REWARD',
  REFERRAL_TIER_REWARD: 'finance.ledgerTypes.REFERRAL_TIER_REWARD',
  REGISTRATION_GIFT: 'finance.ledgerTypes.REGISTRATION_GIFT',
  WITHDRAWAL_HOLD: 'finance.ledgerTypes.WITHDRAWAL_HOLD',
  WITHDRAWAL_RELEASE: 'finance.ledgerTypes.WITHDRAWAL_RELEASE',
  WORK_EARNING: 'finance.ledgerTypes.WORK_EARNING',
} satisfies Record<LedgerApi.LedgerType, string>;

export const collectionOrderStatusMessageKeys = {
  FAILED: 'finance.collectionOrderStatuses.FAILED',
  SUCCEEDED: 'finance.collectionOrderStatuses.SUCCEEDED',
  UNPAID: 'finance.collectionOrderStatuses.UNPAID',
} satisfies Record<DepositApi.CollectionOrderStatus, string>;

export const transferOrderStatusMessageKeys = {
  ACCEPTED: 'finance.transferOrderStatuses.ACCEPTED',
  FAILED: 'finance.transferOrderStatuses.FAILED',
  PROCESSING: 'finance.transferOrderStatuses.PROCESSING',
  REJECTED: 'finance.transferOrderStatuses.REJECTED',
  SUCCEEDED: 'finance.transferOrderStatuses.SUCCEEDED',
} satisfies Record<WithdrawalApi.TransferOrderStatus, string>;

export const depositStatusMessageKeys = {
  CANCELLED: 'finance.depositStatuses.CANCELLED',
  PAID: 'finance.depositStatuses.PAID',
  PENDING: 'finance.depositStatuses.PENDING',
} satisfies Record<DepositApi.DepositStatus, string>;

export const depositSourceMessageKeys = {
  ADMIN: 'finance.depositSources.ADMIN',
  PROVIDER: 'finance.depositSources.PROVIDER',
} satisfies Record<DepositApi.DepositSource, string>;

export const withdrawalStatusMessageKeys = {
  APPROVED: 'finance.withdrawalStatuses.APPROVED',
  PAID: 'finance.withdrawalStatuses.PAID',
  PENDING: 'finance.withdrawalStatuses.PENDING',
  REJECTED: 'finance.withdrawalStatuses.REJECTED',
  TRANSFER_FAILED: 'finance.withdrawalStatuses.TRANSFER_FAILED',
  TRANSFER_INITIATING: 'finance.withdrawalStatuses.TRANSFER_INITIATING',
  TRANSFER_RETRY_PENDING: 'finance.withdrawalStatuses.TRANSFER_RETRY_PENDING',
  TRANSFERRING: 'finance.withdrawalStatuses.TRANSFERRING',
} satisfies Record<WithdrawalApi.WithdrawalStatus, string>;

export const paymentTransactionStatusMessageKeys = {
  CLOSED: 'finance.paymentTransactionStatuses.CLOSED',
  COMPLETED: 'finance.paymentTransactionStatuses.COMPLETED',
  FAILED: 'finance.paymentTransactionStatuses.FAILED',
  IN_PROGRESS: 'finance.paymentTransactionStatuses.IN_PROGRESS',
} satisfies Record<PaymentTransactionApi.PaymentTransactionStatus, string>;

export const paymentTransactionTypeMessageKeys = {
  DEPOSIT: 'finance.paymentTransactionTypes.DEPOSIT',
  WITHDRAWAL: 'finance.paymentTransactionTypes.WITHDRAWAL',
} satisfies Record<PaymentTransactionApi.PaymentTransactionType, string>;

export const paymentOperationMessageKeys = {
  COLLECTION: 'finance.paymentOperations.COLLECTION',
  TRANSFER: 'finance.paymentOperations.TRANSFER',
} satisfies Record<PaymentTransactionApi.PaymentOperation, string>;

export const paymentSubTransactionTypeMessageKeys = {
  INITIAL: 'finance.paymentSubTransactionTypes.INITIAL',
  REPEAT: 'finance.paymentSubTransactionTypes.REPEAT',
} satisfies Record<ProviderCallbackLogApi.PaymentSubTransactionType, string>;

export const paymentSubTransactionOutcomeMessageKeys = {
  FAILED: 'finance.paymentSubTransactionOutcomes.FAILED',
  SUCCEEDED: 'finance.paymentSubTransactionOutcomes.SUCCEEDED',
} satisfies Record<ProviderCallbackLogApi.PaymentSubTransactionOutcome, string>;
