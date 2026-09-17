import type { SettingApi } from '..';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  addCustomerBalance,
  deductCustomerBalance,
  getCustomerInfo,
  getCustomerPage,
  getCustomerSupportSettings,
  getCustomerTeamInfo,
  getCustomerTeamPage,
  getCustomerWithdrawalAccount,
  getRegSetting,
  getSettingLogPage,
  replaceCustomerPassword,
  resetCustomerPaymentPassword,
  saveCustomerWithdrawalAccount,
  updateCustomerAgent,
  updateCustomerDailyEarningRate,
  updateCustomerRealCustomer,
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
    const regSetting: SettingApi.RegSetting = {
      normalRegistrationCountryCodes: ['NG', 'US'],
      regGiftAmount: '25.50',
    };
    await getRegSetting();
    await updateRegSetting(regSetting);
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
      ['/setting/reg/update', regSetting],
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
    const settings: SettingApi.CustomerSupportSettings = {
      supportHours: '10:00 - 22:00',
      telegramBotLink: 'https://t.me/QualitySupportBot',
      telegramChannelLink: null,
      telegramSupportLink: 'https://t.me/Novum009',
      thirdPartySupportScriptUrl:
        'https://support.example.test/client.js?tenant=novum',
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
      realCustomer: true,
      status: true,
    });
    await getCustomerInfo('7/unsafe');
    await getCustomerTeamInfo('7/unsafe');
    await replaceCustomerPassword('7', 'Replaced#456');
    await resetCustomerPaymentPassword('7');
    await updateCustomerStatus('7', false);
    await updateCustomerRealCustomer('7', false);
    await updateCustomerAgent('7', true);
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
      dialCode: '234',
      phone: '8098765432',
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
      ['/customer/agent/update', { agent: true, customerId: '7' }],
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
          dialCode: '234',
          phone: '8098765432',
          customerId: '7',
          paymentBankId: '44',
        },
      ],
    ]);
  });
});
