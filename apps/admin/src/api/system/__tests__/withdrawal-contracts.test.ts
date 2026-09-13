import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  confirmWithdrawalTransferAcknowledged,
  confirmWithdrawalTransferFailed,
  confirmWithdrawalTransferSucceeded,
  getWithdrawalTransferChannels,
  retryWithdrawalTransfer,
  terminateWithdrawalTransfer,
  updateWithdrawalRecipient,
} from '../withdrawal';

const request = vi.hoisted(() => ({ post: vi.fn() }));
vi.mock('#/api/request', () => ({ requestClient: request }));

describe('withdrawal command contracts', () => {
  beforeEach(() => {
    request.post.mockReset();
  });

  it.each([
    [confirmWithdrawalTransferSucceeded, 'succeeded'],
    [confirmWithdrawalTransferFailed, 'failed'],
  ] as const)(
    'targets the expected transaction with optional evidence: %s',
    async (confirm, outcome) => {
      await confirm('WITH/1', 'PT-1', null);
      expect(request.post).toHaveBeenCalledWith(
        `/withdrawal-admin/confirm-transfer-${outcome}/WITH%2F1`,
        { expectedTransactionNo: 'PT-1', reason: null },
      );
    },
  );

  it('acknowledges the selected transaction without a reason field', async () => {
    await confirmWithdrawalTransferAcknowledged('WITH/1', 'PT-1');
    expect(request.post).toHaveBeenCalledWith(
      '/withdrawal-admin/confirm-transfer-acknowledged/WITH%2F1',
      { expectedTransactionNo: 'PT-1' },
    );
  });

  it('retries the selected transaction and preserves distinct initiation and termination inputs', async () => {
    await retryWithdrawalTransfer('WITH/1', 'PT-1');
    await getWithdrawalTransferChannels('WITH/1');
    await terminateWithdrawalTransfer('WITH/1', 'No further payment');
    expect(request.post.mock.calls).toEqual([
      [
        '/withdrawal-admin/retry-transfer/WITH%2F1',
        { expectedTransactionNo: 'PT-1' },
      ],
      ['/withdrawal-admin/transfer-channels/WITH%2F1'],
      [
        '/withdrawal-admin/terminate-transfer/WITH%2F1',
        { reason: 'No further payment' },
      ],
    ]);
  });

  it('changes the recipient without requiring a reason or rewriting account values', async () => {
    const recipient = {
      accountHolder: 'Ada Customer',
      accountNumber: '0123456789',
      paymentBankId: 'BANK-1',
      reason: null,
    };
    await updateWithdrawalRecipient('WITH/1', recipient);
    expect(request.post).toHaveBeenCalledWith(
      '/withdrawal-admin/recipient/WITH%2F1',
      recipient,
    );
  });
});
