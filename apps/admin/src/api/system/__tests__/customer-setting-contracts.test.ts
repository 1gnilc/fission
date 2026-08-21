import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  addCustomerBalance,
  deductCustomerBalance,
  getCustomerInfo,
  getCustomerPage,
  getCustomerSupportSettings,
  getCustomerWithdrawalAccount,
  getRegSetting,
  getSettingLogPage,
  replaceCustomerPassword,
  resetCustomerPaymentPassword,
  saveCustomerWithdrawalAccount,
  updateCustomerDailyEarningRate,
  updateCustomerStatus,
  updateCustomerSupportSettings,
  updateRegSetting,
} from '..';

const request = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('customer and Setting API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.get.mockResolvedValue(undefined);
    request.post.mockResolvedValue(undefined);
  });

  it('uses grouped Reg Setting and immutable log query contracts', async () => {
    await getRegSetting();
    await updateRegSetting({ regGiftAmount: '25.50' });
    await getSettingLogPage({
      adminId: '7',
      createTimeFrom: '2026-08-01T00:00:00Z',
      createTimeTo: '2026-09-01T00:00:00Z',
      currentPage: 2,
      name: 'REG_GIFT_AMOUNT',
      pageSize: 20,
    });

    expect(request.post.mock.calls).toEqual([
      ['/setting/reg'],
      ['/setting/reg/update', { regGiftAmount: '25.50' }],
      [
        '/setting/log/page',
        {
          adminId: '7',
          createTimeFrom: '2026-08-01T00:00:00Z',
          createTimeTo: '2026-09-01T00:00:00Z',
          currentPage: 2,
          name: 'REG_GIFT_AMOUNT',
          pageSize: 20,
        },
      ],
    ]);
  });

  it('replaces Customer Support Settings as one fixed group', async () => {
    const settings = {
      supportHours: '10:00 - 22:00',
      telegramChannelLink: null,
      telegramSupportLink: 'https://t.me/Novum009',
    };

    await getCustomerSupportSettings();
    await updateCustomerSupportSettings(settings);

    expect(request.post.mock.calls).toEqual([
      ['/setting/customer-support/query'],
      ['/setting/customer-support/update', settings],
    ]);
  });

  it('keeps Customer administration read-only outside dedicated actions', async () => {
    await getCustomerPage({
      currentPage: 1,
      dialCode: '234',
      pageSize: 20,
      phone: '8031234567',
      status: true,
    });
    await getCustomerInfo('7/unsafe');
    await replaceCustomerPassword('7', 'Replaced#456');
    await resetCustomerPaymentPassword('7');
    await updateCustomerStatus('7', false);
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

    expect(request.get.mock.calls).toEqual([['/customer/info/7%2Funsafe']]);
    expect(request.post.mock.calls).toEqual([
      [
        '/customer/page',
        {
          currentPage: 1,
          dialCode: '234',
          pageSize: 20,
          phone: '8031234567',
          status: true,
        },
      ],
      [
        '/customer/password/replace',
        { customerId: '7', newPassword: 'Replaced#456' },
      ],
      ['/customer/payment-password/reset', { customerId: '7' }],
      ['/customer/status/update', { customerId: '7', status: false }],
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
