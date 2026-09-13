import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getStatisticsOverview, getStatisticsRange } from '#/api/statistics';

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
    await getStatisticsOverview(overview);
    await getStatisticsRange(range);

    expect(request.post.mock.calls).toEqual([
      ['/statistics/overview', overview],
      ['/statistics/range', range],
    ]);
  });
});
