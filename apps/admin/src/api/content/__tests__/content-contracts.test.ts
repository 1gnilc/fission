import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  createAnnouncement,
  createBanner,
  createNews,
  disableAnnouncement,
  disableBanner,
  disableNews,
  enableAnnouncement,
  enableBanner,
  enableNews,
  getAboutUsInfo,
  getAnnouncementInfo,
  getAnnouncementPage,
  getBannerPage,
  getNewsPage,
  removeAnnouncement,
  removeBanner,
  removeNews,
  searchAnnouncementRecipients,
  setNewsViewCount,
  updateAboutUs,
  updateAnnouncement,
  updateBanner,
  updateNews,
} from '#/api/content';

const request = vi.hoisted(() => ({ post: vi.fn() }));

vi.mock('#/api/request', () => ({ requestClient: request }));

describe('content administration API contracts', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    request.post.mockResolvedValue(undefined);
  });

  it('keeps Banner lifecycle endpoints separate and encodes identities', async () => {
    const data = { imageObjectKey: 'images/banner.png', sort: 2 };
    await getBannerPage({ currentPage: 1, pageSize: 20 });
    await createBanner(data);
    await updateBanner('7/unsafe', data);
    await enableBanner('7/unsafe');
    await disableBanner('7/unsafe');
    await removeBanner('7/unsafe');

    expect(request.post.mock.calls).toEqual([
      ['/banner/page', { currentPage: 1, pageSize: 20 }],
      ['/banner/create', data],
      ['/banner/update/7%2Funsafe', data],
      ['/banner/enable/7%2Funsafe'],
      ['/banner/disable/7%2Funsafe'],
      ['/banner/remove/7%2Funsafe'],
    ]);
  });

  it('keeps View Count outside ordinary News writes', async () => {
    const data = {
      coverImageObjectKey: 'images/cover.png',
      publicationTime: '2026-08-01T10:15:30Z',
      variants: [
        { body: '<p>Body</p>', locale: 'en-US' as const, title: 'Title' },
      ],
    };
    await getNewsPage({ currentPage: 1, pageSize: 20, title: 'Title' });
    await createNews(data);
    await updateNews('8/unsafe', data);
    await enableNews('8/unsafe');
    await disableNews('8/unsafe');
    await setNewsViewCount('8/unsafe', '25');
    await removeNews('8/unsafe');

    expect(request.post.mock.calls).toEqual([
      ['/news/page', { currentPage: 1, pageSize: 20, title: 'Title' }],
      ['/news/create', data],
      ['/news/update/8%2Funsafe', data],
      ['/news/enable/8%2Funsafe'],
      ['/news/disable/8%2Funsafe'],
      ['/news/view-count/8%2Funsafe', { viewCount: '25' }],
      ['/news/remove/8%2Funsafe'],
    ]);
  });

  it('uses the Announcement resource endpoints', async () => {
    const data = {
      scope: 'SPECIFIC_CUSTOMERS' as const,
      recipientIds: ['21', '34'],
      variants: [
        { body: '<p>Body</p>', locale: 'en-US' as const, title: 'Title' },
      ],
    };
    await getAnnouncementPage({ currentPage: 1, pageSize: 20 });
    await getAnnouncementInfo('9/unsafe');
    await searchAnnouncementRecipients('234', '8012');
    await createAnnouncement(data);
    await updateAnnouncement('9/unsafe', data);
    await enableAnnouncement('9/unsafe');
    await disableAnnouncement('9/unsafe');
    await removeAnnouncement('9/unsafe');

    expect(request.post.mock.calls).toEqual([
      ['/announcement/page', { currentPage: 1, pageSize: 20 }],
      ['/announcement/info/9%2Funsafe'],
      [
        '/announcement/recipient/search',
        { dialCode: '234', phonePrefix: '8012' },
      ],
      ['/announcement/create', data],
      ['/announcement/update/9%2Funsafe', data],
      ['/announcement/enable/9%2Funsafe'],
      ['/announcement/disable/9%2Funsafe'],
      ['/announcement/remove/9%2Funsafe'],
    ]);
  });

  it('reads and updates the singleton About Us Content through update-only endpoints', async () => {
    const data = {
      variants: [
        { body: '<p>About Fission</p>', locale: 'en-US' as const },
        { body: '<p>Game da Fission</p>', locale: 'ha-NG' as const },
      ],
    };

    await getAboutUsInfo();
    await updateAboutUs(data);

    expect(request.post.mock.calls).toEqual([
      ['/about-us/info'],
      ['/about-us/update', data],
    ]);
  });
});
