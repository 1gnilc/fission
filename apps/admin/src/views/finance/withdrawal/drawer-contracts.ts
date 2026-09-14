import type { WithdrawalApi } from '#/api/finance';

type WithdrawalSummary = Pick<
  WithdrawalApi.WithdrawalRecord,
  'amount' | 'id' | 'transactionNo'
>;

export interface ReasonConfirmationData {
  withdrawal: WithdrawalSummary;
  title: string;
  impact: string;
  reasonLabel: string;
  submit: (reason: string) => Promise<unknown>;
}

export interface TransferReconciliationData {
  withdrawal: WithdrawalSummary;
  title: string;
  impact: string;
  submit: (reason: null | string) => Promise<unknown>;
}

export interface TransferAcknowledgementData {
  withdrawal: WithdrawalSummary;
}

export interface TransferRetryData {
  withdrawal: WithdrawalSummary & { transactionNo: string };
}

export interface RemarkData {
  withdrawal: Pick<WithdrawalApi.WithdrawalRecord, 'remark'> &
    WithdrawalSummary;
}

export interface WithdrawalDetailData {
  withdrawalId: string;
}

export type RecipientData = Pick<
  WithdrawalApi.WithdrawalRecord,
  'accountHolder' | 'accountNumber' | 'id' | 'paymentBankId'
>;

export type TransferInitiationData = Pick<
  WithdrawalApi.WithdrawalRecord,
  'accountHolder' | 'accountNumber' | 'amount' | 'bankName' | 'id'
>;
