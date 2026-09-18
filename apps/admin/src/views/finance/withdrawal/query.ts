import type { WithdrawalApi } from '#/api/finance';
import type { PageParams } from '#/api/types';

import { trimToNull } from '@vben/utils';

import { toUtcRange } from '../../query';

/** 提现筛选表单；本地时间范围在构造请求时转换为 UTC 闭区间。 */
export interface WithdrawalQueryFormValues {
  /** 金额上限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
  amountMax?: string;
  /** 金额下限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
  amountMin?: string;
  /** 申请时间的本地起止文本；未选择时省略。 */
  appliedRange?: [string, string];
  /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
  dialCode?: string;
  /** 支付时间的本地起止文本；未选择时省略。 */
  paidRange?: [string, string];
  /** 本地手机号，与国际电话区号共同构成客户身份。 */
  phone?: string;
  /** 审核时间的本地起止文本；未选择时省略。 */
  reviewedRange?: [string, string];
  /** 提现业务状态筛选；未选择时省略。 */
  status?: WithdrawalApi.WithdrawalStatus;
  /** 转账尝试交易编号筛选；空白在提交时清除。 */
  transactionNo?: string;
}

export function toWithdrawalQuery(
  values: WithdrawalQueryFormValues,
  page: PageParams,
): WithdrawalApi.WithdrawalQuery {
  const filters = trimToNull({
    amountMax: values.amountMax,
    amountMin: values.amountMin,
    dialCode: values.dialCode,
    phone: values.phone,
    transactionNo: values.transactionNo,
  });
  const applied = toUtcRange(values.appliedRange);
  const reviewed = toUtcRange(values.reviewedRange);
  const paid = toUtcRange(values.paidRange);
  return {
    ...filters,
    currentPage: page.currentPage,
    pageSize: page.pageSize,
    appliedFrom: applied.from,
    appliedTo: applied.to,
    reviewedFrom: reviewed.from,
    reviewedTo: reviewed.to,
    paidFrom: paid.from,
    paidTo: paid.to,
    status: values.status,
  };
}
