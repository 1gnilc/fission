import { requestClient } from '#/api/request';

export namespace WithdrawalAmountOptionApi {
  export interface WithdrawalAmountOption {
    amount: string;
    createTime: string;
    id: string;
    updateTime: null | string;
  }
}

export function getWithdrawalAmountOptions() {
  return requestClient.post<WithdrawalAmountOptionApi.WithdrawalAmountOption[]>(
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
