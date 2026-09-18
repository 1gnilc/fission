import type { WithdrawalApi } from '#/api/finance';

/** 提现操作可用性判断使用的业务状态，沿用提现状态契约。 */
type Status = WithdrawalApi.WithdrawalStatus;

export function canRejectWithdrawal(status: Status) {
  return status === 'PENDING' || status === 'APPROVED';
}

export function canStartTransferAttempt(status: Status) {
  return status === 'APPROVED' || status === 'TRANSFER_RETRY_PENDING';
}

export function canReconcileTransfer(status: Status) {
  return status === 'TRANSFER_INITIATING' || status === 'TRANSFERRING';
}

export function canEditRecipient(status: Status) {
  return canRejectWithdrawal(status) || status === 'TRANSFER_RETRY_PENDING';
}
