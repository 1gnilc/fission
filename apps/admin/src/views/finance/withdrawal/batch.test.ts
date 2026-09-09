import { describe, expect, it } from 'vitest';

import { FinanceApi } from '#/api';

import { isWithdrawalBatchEligible } from './batch';

function withdrawal(status: FinanceApi.WithdrawalStatus) {
  return { status };
}

describe('withdrawal batch eligibility', () => {
  it('matches the confirmed status matrix for each batch operation', () => {
    const statuses = FinanceApi.WithdrawalStatuses;

    expect(
      statuses.filter((status) =>
        isWithdrawalBatchEligible('approve', withdrawal(status)),
      ),
    ).toEqual(['PENDING']);
    expect(
      statuses.filter((status) =>
        isWithdrawalBatchEligible('reject', withdrawal(status)),
      ),
    ).toEqual(['PENDING', 'APPROVED']);
    expect(
      statuses.filter((status) =>
        isWithdrawalBatchEligible('transfer', withdrawal(status)),
      ),
    ).toEqual(['APPROVED', 'TRANSFER_RETRY_PENDING']);
  });
});
