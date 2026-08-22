import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  getApplicableAnnouncements,
  getCurrentAboutUsContent,
  getCustomerSupportSettings,
  getEnabledBanners,
  getEnabledNewsDetail,
  getEnabledNewsPage,
} from '#/api/core/content';

const request = vi.hoisted(() => ({ post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('public Content API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.post.mockResolvedValue(undefined);
  });

  it('uses public read endpoints and encodes News identity', async () => {
    await getCurrentAboutUsContent();
    await getEnabledBanners();
    await getEnabledNewsPage({ currentPage: 2, pageSize: 10 });
    await getEnabledNewsDetail('7/unsafe');
    await getApplicableAnnouncements();
    await getCustomerSupportSettings();

    expect(request.post.mock.calls).toEqual([
      ['/about-us/current'],
      ['/banner/enabled/list'],
      ['/news/enabled/page', { currentPage: 2, pageSize: 10 }],
      ['/news/enabled/detail/7%2Funsafe'],
      ['/announcement/applicable/list'],
      ['/content/customer-support'],
    ]);
  });
});
