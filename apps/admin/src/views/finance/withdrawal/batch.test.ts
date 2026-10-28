import { describe, expect, it } from 'vitest';

import { FinanceApi } from '#/api';

import { isWithdrawalBatchEligible } from './batch';

function withdrawal(
  status: FinanceApi.WithdrawalStatus,
  transferChannelAvailable = true,
) {
  return { status, transferChannelAvailable };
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

  it('prevents selecting a transfer when the bank has no available channel', () => {
    expect(
      isWithdrawalBatchEligible('transfer', withdrawal('APPROVED', false)),
    ).toBe(false);
    expect(
      isWithdrawalBatchEligible(
        'transfer',
        withdrawal('TRANSFER_RETRY_PENDING', false),
      ),
    ).toBe(false);
    expect(
      isWithdrawalBatchEligible('approve', withdrawal('PENDING', false)),
    ).toBe(true);
    expect(
      isWithdrawalBatchEligible('reject', withdrawal('APPROVED', false)),
    ).toBe(true);
  });
});
