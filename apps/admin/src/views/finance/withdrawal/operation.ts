import type { FinanceApi } from '#/api';

export type WithdrawalOperation =
  | 'acknowledged'
  | 'failed'
  | 'reject'
  | 'remark'
  | 'retry'
  | 'succeeded'
  | 'terminate';

export interface WithdrawalOperationData {
  operation: WithdrawalOperation;
  withdrawal: FinanceApi.Withdrawal;
}
