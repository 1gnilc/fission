import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  addCustomerBalance,
  deductCustomerBalance,
  getCustomerInfo,
  getCustomerPage,
  getCustomerTeamInfo,
  getCustomerTeamPage,
  getCustomerWithdrawalAccount,
  replaceCustomerPassword,
  resetCustomerPaymentPassword,
  saveCustomerWithdrawalAccount,
  updateCustomerDailyEarningRate,
  updateCustomerRealCustomer,
  updateCustomerStatus,
} from '#/api/customer';

const request = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('customer API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.get.mockResolvedValue(undefined);
    request.post.mockResolvedValue(undefined);
  });

  it('keeps Customer administration read-only outside dedicated actions', async () => {
    await getCustomerPage({
      currentPage: 1,
      dialCode: '234',
      pageSize: 20,
      phone: '8031234567',
      realCustomer: true,
      status: true,
    });
    await getCustomerInfo('7/unsafe');
    await getCustomerTeamInfo('7/unsafe');
    await replaceCustomerPassword('7', 'Replaced#456');
    await resetCustomerPaymentPassword('7');
    await updateCustomerStatus('7', false);
    await updateCustomerRealCustomer('7', false);
    await getCustomerTeamPage({
      currentPage: 1,
      customerId: '7',
      level: 2,
      pageSize: 20,
    });
    await addCustomerBalance({ amount: '25.50', customerId: '7' });
    await deductCustomerBalance({ amount: '5.25', customerId: '7' });
    await updateCustomerDailyEarningRate('7', '8.25');
    await getCustomerWithdrawalAccount('7/unsafe');
    await saveCustomerWithdrawalAccount({
      accountHolder: 'Amina Bello',
      accountNumber: 'AB1234',
      customerId: '7',
      paymentBankId: '44',
    });

    expect(request.get.mock.calls).toEqual([
      ['/customer/info/7%2Funsafe'],
      ['/customer/team-info/7%2Funsafe'],
    ]);
    expect(request.post.mock.calls).toEqual([
      [
        '/customer/page',
        {
          currentPage: 1,
          dialCode: '234',
          pageSize: 20,
          phone: '8031234567',
          realCustomer: true,
          status: true,
        },
      ],
      [
        '/customer/password/replace',
        { customerId: '7', newPassword: 'Replaced#456' },
      ],
      ['/customer/payment-password/reset', { customerId: '7' }],
      ['/customer/status/update', { customerId: '7', status: false }],
      [
        '/customer/real-customer/update',
        { customerId: '7', realCustomer: false },
      ],
      [
        '/customer/team/page',
        { currentPage: 1, customerId: '7', level: 2, pageSize: 20 },
      ],
      ['/customer/balance/add', { amount: '25.50', customerId: '7' }],
      ['/customer/balance/deduct', { amount: '5.25', customerId: '7' }],
      [
        '/customer/daily-earning-rate/update',
        { customerId: '7', dailyEarningRateOverride: '8.25' },
      ],
      ['/customer/withdrawal-account/7%2Funsafe'],
      [
        '/customer/withdrawal-account/save',
        {
          accountHolder: 'Amina Bello',
          accountNumber: 'AB1234',
          customerId: '7',
          paymentBankId: '44',
        },
      ],
    ]);
  });
});
