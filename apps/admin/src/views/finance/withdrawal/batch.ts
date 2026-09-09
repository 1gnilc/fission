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
  withdrawal: Pick<FinanceApi.Withdrawal, 'status'>,
) {
  return eligibleStatuses[operation].has(withdrawal.status);
}
