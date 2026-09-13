import type {
  DepositApi,
  LedgerApi,
  PaymentTransactionApi,
  ProviderCallbackLogApi,
  WithdrawalApi,
} from '#/api/finance';
import type { SettingApi } from '#/api/setting';

export const referralTierMessageKeys = {
  DIAMOND: 'page.referralTiers.DIAMOND',
  GOLD: 'page.referralTiers.GOLD',
  PLATINUM: 'page.referralTiers.PLATINUM',
  REGULAR: 'page.referralTiers.REGULAR',
} satisfies Record<SettingApi.ReferralTier, string>;

export const ledgerDirectionMessageKeys = {
  EXPENSE: 'page.finance.ledgerDirections.EXPENSE',
  INCOME: 'page.finance.ledgerDirections.INCOME',
} satisfies Record<LedgerApi.LedgerDirection, string>;

export const ledgerTypeMessageKeys = {
  COMPANY_REWARD: 'page.finance.ledgerTypes.COMPANY_REWARD',
  DEPOSIT: 'page.finance.ledgerTypes.DEPOSIT',
  DEPOSIT_GIFT: 'page.finance.ledgerTypes.DEPOSIT_GIFT',
  PENALTY: 'page.finance.ledgerTypes.PENALTY',
  PRODUCT_EARNING_TRANSFER: 'page.finance.ledgerTypes.PRODUCT_EARNING_TRANSFER',
  PRODUCT_PURCHASE: 'page.finance.ledgerTypes.PRODUCT_PURCHASE',
  REFERRAL_LEVEL_REWARD: 'page.finance.ledgerTypes.REFERRAL_LEVEL_REWARD',
  REFERRAL_TIER_REWARD: 'page.finance.ledgerTypes.REFERRAL_TIER_REWARD',
  REGISTRATION_GIFT: 'page.finance.ledgerTypes.REGISTRATION_GIFT',
  WITHDRAWAL_HOLD: 'page.finance.ledgerTypes.WITHDRAWAL_HOLD',
  WITHDRAWAL_RELEASE: 'page.finance.ledgerTypes.WITHDRAWAL_RELEASE',
  WORK_EARNING: 'page.finance.ledgerTypes.WORK_EARNING',
} satisfies Record<LedgerApi.LedgerType, string>;

export const collectionOrderStatusMessageKeys = {
  FAILED: 'page.finance.collectionOrderStatuses.FAILED',
  SUCCEEDED: 'page.finance.collectionOrderStatuses.SUCCEEDED',
  UNPAID: 'page.finance.collectionOrderStatuses.UNPAID',
} satisfies Record<DepositApi.CollectionOrderStatus, string>;

export const transferOrderStatusMessageKeys = {
  ACCEPTED: 'page.finance.transferOrderStatuses.ACCEPTED',
  FAILED: 'page.finance.transferOrderStatuses.FAILED',
  PROCESSING: 'page.finance.transferOrderStatuses.PROCESSING',
  REJECTED: 'page.finance.transferOrderStatuses.REJECTED',
  SUCCEEDED: 'page.finance.transferOrderStatuses.SUCCEEDED',
} satisfies Record<WithdrawalApi.TransferOrderStatus, string>;

export const depositStatusMessageKeys = {
  CANCELLED: 'page.finance.depositStatuses.CANCELLED',
  PAID: 'page.finance.depositStatuses.PAID',
  PENDING: 'page.finance.depositStatuses.PENDING',
} satisfies Record<DepositApi.DepositStatus, string>;

export const depositSourceMessageKeys = {
  ADMIN: 'page.finance.depositSources.ADMIN',
  PROVIDER: 'page.finance.depositSources.PROVIDER',
} satisfies Record<DepositApi.DepositSource, string>;

export const withdrawalStatusMessageKeys = {
  APPROVED: 'page.finance.withdrawalStatuses.APPROVED',
  PAID: 'page.finance.withdrawalStatuses.PAID',
  PENDING: 'page.finance.withdrawalStatuses.PENDING',
  REJECTED: 'page.finance.withdrawalStatuses.REJECTED',
  TRANSFER_FAILED: 'page.finance.withdrawalStatuses.TRANSFER_FAILED',
  TRANSFER_INITIATING: 'page.finance.withdrawalStatuses.TRANSFER_INITIATING',
  TRANSFER_RETRY_PENDING:
    'page.finance.withdrawalStatuses.TRANSFER_RETRY_PENDING',
  TRANSFERRING: 'page.finance.withdrawalStatuses.TRANSFERRING',
} satisfies Record<WithdrawalApi.WithdrawalStatus, string>;

export const paymentTransactionStatusMessageKeys = {
  CLOSED: 'page.finance.paymentTransactionStatuses.CLOSED',
  COMPLETED: 'page.finance.paymentTransactionStatuses.COMPLETED',
  FAILED: 'page.finance.paymentTransactionStatuses.FAILED',
  IN_PROGRESS: 'page.finance.paymentTransactionStatuses.IN_PROGRESS',
} satisfies Record<PaymentTransactionApi.PaymentTransactionStatus, string>;

export const paymentTransactionTypeMessageKeys = {
  DEPOSIT: 'page.finance.paymentTransactionTypes.DEPOSIT',
  WITHDRAWAL: 'page.finance.paymentTransactionTypes.WITHDRAWAL',
} satisfies Record<PaymentTransactionApi.PaymentTransactionType, string>;

export const paymentOperationMessageKeys = {
  COLLECTION: 'page.finance.paymentOperations.COLLECTION',
  TRANSFER: 'page.finance.paymentOperations.TRANSFER',
} satisfies Record<PaymentTransactionApi.PaymentOperation, string>;

export const paymentSubTransactionTypeMessageKeys = {
  INITIAL: 'page.finance.paymentSubTransactionTypes.INITIAL',
  REPEAT: 'page.finance.paymentSubTransactionTypes.REPEAT',
} satisfies Record<ProviderCallbackLogApi.PaymentSubTransactionType, string>;

export const paymentSubTransactionOutcomeMessageKeys = {
  FAILED: 'page.finance.paymentSubTransactionOutcomes.FAILED',
  SUCCEEDED: 'page.finance.paymentSubTransactionOutcomes.SUCCEEDED',
} satisfies Record<ProviderCallbackLogApi.PaymentSubTransactionOutcome, string>;
