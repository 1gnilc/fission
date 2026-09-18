import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  approveWithdrawal,
  completeAdminDeposit,
  confirmWithdrawalTransferFailed,
  confirmWithdrawalTransferSucceeded,
  createPaymentChannel,
  getAdminDepositDetail,
  getAdminDepositPage,
  getAdminLedgerPage,
  getAdminWithdrawalDetail,
  getAdminWithdrawalPage,
  getAdminWithdrawalPendingCount,
  getPaymentBankPage,
  getPaymentChannel,
  getPaymentTransactionData,
  getPaymentTransactionPage,
  getProviderCallbackLogPage,
  getProviderCallbackPayload,
  initiateWithdrawalTransfer,
  queryAdminDepositOrder,
  queryAdminWithdrawalTransferOrder,
  queryPaymentChannelMchBalance,
  rejectWithdrawal,
  updatePaymentChannel,
  updateWithdrawalRemark,
} from '..';

const request = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('finance operation API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.get.mockResolvedValue(undefined);
    request.post.mockResolvedValue(undefined);
  });

  it('keeps Deposit detail, completion, callback logs, and payload separate', async () => {
    const query = {
      createdFrom: '2026-08-01T00:00:00.000Z',
      createdTo: '2026-09-01T00:00:00.000Z',
      currentPage: 2,
      paidFrom: '2026-08-10T00:00:00.000Z',
      paidTo: '2026-08-11T00:00:00.000Z',
      pageSize: 20,
      transactionNo: 'TXN-1',
    };

    await getAdminDepositPage(query);
    await getAdminDepositDetail('TXN/1');
    await completeAdminDeposit('TXN/1', '100.123456', 'Confirmed by provider');
    await getProviderCallbackLogPage({
      currentPage: 1,
      pageSize: 20,
      transactionNo: 'TXN-1',
    });
    await getProviderCallbackPayload('LOG/1');

    expect(request.post.mock.calls).toEqual([
      ['/deposit-admin/page', query],
      ['/deposit-admin/info/TXN%2F1'],
      [
        '/deposit-admin/complete/TXN%2F1',
        { amount: '100.123456', reason: 'Confirmed by provider' },
      ],
      [
        '/provider-callback-log/page',
        { currentPage: 1, pageSize: 20, transactionNo: 'TXN-1' },
      ],
      ['/provider-callback-log/payload/LOG%2F1'],
    ]);
    expect(request.get).not.toHaveBeenCalled();
  });

  it('loads a Payment Channel without returning write-only secrets', async () => {
    await getPaymentChannel('9/unsafe');
    await queryPaymentChannelMchBalance('9/unsafe');

    expect(request.post.mock.calls).toEqual([
      ['/payment-channel/info/9%2Funsafe'],
      ['/payment-channel/query-mch-balance/9%2Funsafe'],
    ]);
  });

  it('queries Payment Banks through the paginated Admin endpoint', async () => {
    const query = {
      bankCode: 'NGR044',
      currentPage: 3,
      name: 'Access Bank',
      pageSize: 50,
      provider: 'nekpay' as const,
      symbol: 'ACCESSBANK',
    };

    await getPaymentBankPage(query);

    expect(request.post).toHaveBeenCalledWith('/payment-bank/page', query);
  });

  it('keeps the Payment Transaction page projection separate from lazy data', async () => {
    const query = {
      currentPage: 2,
      initiatedFrom: '2026-08-28T00:00:00.000Z',
      initiatedTo: '2026-08-28T23:59:59.999Z',
      pageSize: 20,
      provider: 'shpay' as const,
      providerTransactionNo: 'SP-88',
      status: 'COMPLETED' as const,
      transactionNo: 'PT-88',
      type: 'WITHDRAWAL' as const,
    };

    await getPaymentTransactionPage(query);
    await getPaymentTransactionData('9/unsafe');

    expect(request.post.mock.calls).toEqual([
      ['/payment-transaction/page', query],
      ['/payment-transaction/data/9%2Funsafe'],
    ]);
  });

  it('writes Payment Channel Priority and explicit Query Capability pairs', async () => {
    const configured = {
      collectionEndpoint: 'https://provider.test/collection',
      collectionOrderQueryEndpoint: 'https://provider.test/query/collection',
      collectionOrderQuerySecret: 'collection-query-secret',
      collectionSecret: 'collection-secret',
      enabled: true,
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: 'https://provider.test/query/balance',
      mchBalanceQuerySecret: 'balance-query-secret',
      mchId: 'merchant',
      priority: 9,
      provider: 'nekpay' as const,
      providerChannelCode: '520',
      title: 'Provider Pay',
      transferEndpoint: 'https://provider.test/transfer',
      transferOrderQueryEndpoint: 'https://provider.test/query/transfer',
      transferOrderQuerySecret: 'transfer-query-secret',
      transferSecret: 'transfer-secret',
    };
    const disabledQueries = {
      collectionEndpoint: configured.collectionEndpoint,
      collectionOrderQueryEndpoint: null,
      enabled: true,
      bankListQueryEndpoint: null,
      mchBalanceQueryEndpoint: null,
      mchId: configured.mchId,
      priority: 0,
      provider: configured.provider,
      providerChannelCode: configured.providerChannelCode,
      title: configured.title,
      transferEndpoint: configured.transferEndpoint,
      transferOrderQueryEndpoint: null,
    };

    await createPaymentChannel(configured);
    await updatePaymentChannel('9/unsafe', disabledQueries);

    expect(request.post.mock.calls).toEqual([
      ['/payment-channel/create', configured],
      ['/payment-channel/update/9%2Funsafe', disabledQueries],
    ]);
  });

  it('keeps Withdrawal state transitions and remark operations independent', async () => {
    const query = {
      appliedFrom: '2026-08-01T00:00:00.000Z',
      appliedTo: '2026-09-01T00:00:00.000Z',
      currentPage: 1,
      pageSize: 50,
      paidFrom: '2026-08-20T00:00:00.000Z',
      paidTo: '2026-08-21T00:00:00.000Z',
      reviewedFrom: '2026-08-10T00:00:00.000Z',
      reviewedTo: '2026-08-11T00:00:00.000Z',
    };

    await getAdminWithdrawalPage(query);
    await getAdminWithdrawalDetail('3/unsafe');
    await approveWithdrawal('3');
    await rejectWithdrawal('4', 'Identity mismatch');
    await initiateWithdrawalTransfer('5', '9');
    await queryAdminWithdrawalTransferOrder('PT/5');
    await confirmWithdrawalTransferSucceeded('6', 'Bank confirmed credit');
    await confirmWithdrawalTransferFailed('8', 'Bank confirmed rejection');
    await updateWithdrawalRemark('7', 'Bank reference 123');

    expect(request.post.mock.calls).toEqual([
      ['/withdrawal-admin/page', query],
      ['/withdrawal-admin/info/3%2Funsafe'],
      ['/withdrawal-admin/approve/3'],
      ['/withdrawal-admin/reject/4', { reason: 'Identity mismatch' }],
      [
        '/withdrawal-admin/initiate-transfer/5',
        { paymentChannelId: '9' },
        { showErrorMessage: true, timeout: 130_000 },
      ],
      [
        '/withdrawal-admin/query-transfer-order/PT%2F5',
        undefined,
        { timeout: 130_000 },
      ],
      [
        '/withdrawal-admin/confirm-transfer-succeeded/6',
        { reason: 'Bank confirmed credit' },
      ],
      [
        '/withdrawal-admin/confirm-transfer-failed/8',
        { reason: 'Bank confirmed rejection' },
      ],
      ['/withdrawal-admin/remark/7', { remark: 'Bank reference 123' }],
    ]);
  });

  it('queries the pending Withdrawal count without global error feedback', async () => {
    const controller = new AbortController();
    await getAdminWithdrawalPendingCount(controller.signal);

    expect(request.post).toHaveBeenCalledWith(
      '/withdrawal-admin/pending-count',
      undefined,
      { showErrorMessage: false, signal: controller.signal },
    );
  });

  it('queries a Deposit Provider order without mutating local state', async () => {
    await queryAdminDepositOrder('DEP/1');

    expect(request.post).toHaveBeenCalledWith(
      '/deposit-admin/query-order/DEP%2F1',
    );
  });

  it('queries the complete read-only Admin ledger contract', async () => {
    const query = {
      createdFrom: '2026-08-01T00:00:00.000Z',
      createdTo: '2026-09-01T00:00:00.000Z',
      currentPage: 1,
      direction: 'INCOME' as const,
      pageSize: 20,
      ref: 'PAY-1',
      type: 'DEPOSIT' as const,
    };

    await getAdminLedgerPage(query);

    expect(request.post).toHaveBeenCalledWith(
      '/customer-ledger-admin/page',
      query,
    );
  });
});
