import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getPaymentBankPage } from '#/api/core/finance';

const request = vi.hoisted(() => ({ post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('customer Finance API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.post.mockResolvedValue(undefined);
  });

  it('queries one enabled Payment Bank page with an optional Bank Name', async () => {
    const controller = new AbortController();

    await getPaymentBankPage(2, 30, 'Access', controller.signal);
    await getPaymentBankPage(1, 30);

    expect(request.post.mock.calls).toEqual([
      [
        '/payment-bank/enabled/page',
        { currentPage: 2, name: 'Access', pageSize: 30 },
        { signal: controller.signal },
      ],
      [
        '/payment-bank/enabled/page',
        { currentPage: 1, name: undefined, pageSize: 30 },
        { signal: undefined },
      ],
    ]);
  });
});
