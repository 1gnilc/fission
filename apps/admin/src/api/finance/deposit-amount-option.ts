import { requestClient } from '#/api/request';

export namespace DepositAmountOptionApi {
  /** 可选择的充值目标金额与赠金档位，创建充值时保存快照。 */
  export interface DepositAmountOption {
    /** 充值目标金额，NGN 十进制字符串，输出至少两位小数；作为赠金门槛，不限制实际收款。 */
    amount: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 充值档位赠金快照，NGN 十进制字符串，输出至少两位小数；达到目标金额时最多入账一次。 */
    gift: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime: null | string;
  }

  /** 充值档位创建或更新输入；金额与赠金沿用档位契约。 */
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
