import type { SettingApi } from '#/api/setting';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  getCustomerSupportSettings,
  getRegSetting,
  getSettingLogPage,
  updateCustomerSupportSettings,
  updateRegSetting,
} from '#/api/setting';

const request = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('setting API contracts', () => {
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
    };

    await getCustomerSupportSettings();
    await updateCustomerSupportSettings(settings);

    expect(request.post.mock.calls).toEqual([
      ['/setting/customer-support/query'],
      ['/setting/customer-support/update', settings],
    ]);
  });
});
