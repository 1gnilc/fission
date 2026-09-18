import { requestClient } from '#/api/request';

export namespace WithdrawalAmountOptionApi {
  /** 可选提现金额档位；只向客户返回处于当前提现范围内的档位。 */
  export interface WithdrawalAmountOption {
    /** 提现档位金额，整 NGN 金额，以十进制字符串传输。 */
    amount: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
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
