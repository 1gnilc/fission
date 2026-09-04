import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getStatisticsOverview, getStatisticsRange, StatisticsApi } from '..';

const request = vi.hoisted(() => ({ post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('statistics API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.post.mockResolvedValue(undefined);
  });

  it('sends UTC closed ranges and the selected trend timezone', async () => {
    const overview = {
      from: '2026-08-27T23:00:00.000Z',
      to: '2026-08-28T03:47:19.000Z',
    };
    const range = {
      from: '2026-08-21T23:00:00.000Z',
      granularity: 'DAY' as const,
      timezone: 'Africa/Lagos',
      to: '2026-08-28T03:47:19.000Z',
    };
    const overviewResponse: StatisticsApi.Overview = {
      currentOnlineCustomerCount: '4',
      todayActiveCustomerCount: '9',
      todayDepositAmount: '150.25',
      todayDepositCustomerCount: '2',
      todayFirstDepositCustomerCount: '1',
      todayInvitedEverDepositedCustomerCount: '2',
      todayInvitedRegistrationCustomerCount: '5',
      todayNewCustomerCount: '3',
      todayWithdrawalAmount: '80.00',
      todayWorkEarningAmount: '12.50',
      totalCustomerCount: '30',
      totalDepositAmount: '900.50',
      totalDepositCustomerCount: '12',
      totalInvitedEverDepositedCustomerCount: '11',
      totalInvitedRegistrationCustomerCount: '25',
      totalWithdrawalAmount: '400.00',
      totalWorkEarningAmount: '120.00',
    };
    request.post.mockResolvedValueOnce(overviewResponse);

    const result = await getStatisticsOverview(overview);
    await getStatisticsRange(range);

    expect(result).toBe(overviewResponse);
    expect(request.post.mock.calls).toEqual([
      ['/statistics/overview', overview],
      ['/statistics/range', range],
    ]);
  });
});
