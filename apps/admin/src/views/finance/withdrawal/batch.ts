import type { FinanceApi } from '#/api';

export type WithdrawalBatchOperation = 'approve' | 'reject' | 'transfer';

const eligibleStatuses: Record<
  WithdrawalBatchOperation,
  ReadonlySet<FinanceApi.WithdrawalStatus>
> = {
  approve: new Set(['PENDING']),
  reject: new Set(['APPROVED', 'PENDING']),
  transfer: new Set(['APPROVED', 'TRANSFER_RETRY_PENDING']),
};

export function isWithdrawalBatchEligible(
  operation: WithdrawalBatchOperation,
  withdrawal: Pick<
    FinanceApi.Withdrawal,
    'status' | 'transferChannelAvailable'
  >,
) {
  return (
    isWithdrawalBatchStatusEligible(operation, withdrawal.status) &&
    (operation !== 'transfer' || withdrawal.transferChannelAvailable)
  );
}

export function isWithdrawalBatchStatusEligible(
  operation: WithdrawalBatchOperation,
  status: FinanceApi.WithdrawalStatus,
) {
  return eligibleStatuses[operation].has(status);
}
