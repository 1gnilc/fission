import { requestClient } from '#/api/request';

export namespace DepositAmountOptionApi {
  export interface DepositAmountOption {
    amount: string;
    createTime: string;
    gift: string;
    id: string;
    updateTime: null | string;
  }

  export type DepositAmountOptionInput = Pick<
    DepositAmountOption,
    'amount' | 'gift'
  >;
}

export function getDepositAmountOptions() {
  return requestClient.post<DepositAmountOptionApi.DepositAmountOption[]>(
    '/deposit-amount-option/list',
  );
}

export function createDepositAmountOption(
  data: DepositAmountOptionApi.DepositAmountOptionInput,
) {
  return requestClient.post<string>('/deposit-amount-option/create', data);
}

export function updateDepositAmountOption(
  id: string,
  data: DepositAmountOptionApi.DepositAmountOptionInput,
) {
  return requestClient.post<null>(
    `/deposit-amount-option/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function removeDepositAmountOption(id: string) {
  return requestClient.post<null>(
    `/deposit-amount-option/remove/${encodeURIComponent(id)}`,
  );
}
