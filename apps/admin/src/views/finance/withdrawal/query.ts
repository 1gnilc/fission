import type { WithdrawalApi } from '#/api/finance';
import type { PageParams } from '#/api/types';

import { trimToNull } from '@vben/utils';

import { toUtcRange } from '../../query';

export interface WithdrawalQueryFormValues {
  amountMax?: string;
  amountMin?: string;
  appliedRange?: [string, string];
  dialCode?: string;
  paidRange?: [string, string];
  phone?: string;
  reviewedRange?: [string, string];
  status?: WithdrawalApi.WithdrawalStatus;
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
