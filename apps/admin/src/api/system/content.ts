import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace ContentApi {
  export const Locales = ['en-US', 'ha-NG', 'yo-NG'] as const;
  export type Locale = (typeof Locales)[number];

  export const AnnouncementScopes = [
    'ALL_CUSTOMERS',
    'SPECIFIC_CUSTOMERS',
  ] as const;
  export const AnnouncementRecipientLimit = 1000;
  export type AnnouncementScope = (typeof AnnouncementScopes)[number];

  export interface BodyVariant {
    body: string;
    locale: Locale;
  }

  export interface Variant extends BodyVariant {
    title: string;
  }

  export interface Banner {
    createTime: string;
    enabled: boolean;
    id: string;
    imageObjectKey: string;
    imageUrl: string;
    sort: number;
    updateTime?: null | string;
  }

  export interface News {
    coverImageObjectKey: string;
    coverImageUrl: string;
    createTime: string;
    enabled: boolean;
    id: string;
    publicationTime: string;
    updateTime?: null | string;
    variants: Variant[];
    viewCount: string;
  }

  export interface NewsQuery extends PageParams {
    enabled?: boolean;
    publicationTimeFrom?: string;
    publicationTimeTo?: string;
    title?: string;
  }

  export interface Announcement {
    scope: AnnouncementScope;
    createTime: string;
    enabled: boolean;
    id: string;
    publishedAt: null | string;
    recipientCount: number;
    updateTime?: null | string;
    variants: Variant[];
  }

  export interface AnnouncementRecipient {
    dialCode: string;
    id: string;
    phone: string;
  }

  export interface AnnouncementDetail {
    scope: AnnouncementScope;
    enabled: boolean;
    id: string;
    recipients: AnnouncementRecipient[];
    variants: Variant[];
  }
}

export type BannerInput = Pick<ContentApi.Banner, 'imageObjectKey' | 'sort'>;
export type NewsInput = Pick<
  ContentApi.News,
  'coverImageObjectKey' | 'publicationTime' | 'variants'
>;
export type AnnouncementInput = Pick<
  ContentApi.Announcement,
  'scope' | 'variants'
> & { recipientIds: string[] };
export interface AboutUsInput {
  variants: ContentApi.BodyVariant[];
}

export function getBannerPage(params?: PageParams) {
  return requestClient.post<PageResult<ContentApi.Banner>>(
    '/banner/page',
    params,
  );
}

export function createBanner(data: BannerInput) {
  return requestClient.post<null>('/banner/create', data);
}

export function updateBanner(bannerId: string, data: BannerInput) {
  return requestClient.post<null>(
    `/banner/update/${encodeURIComponent(bannerId)}`,
    data,
  );
}

export function enableBanner(bannerId: string) {
  return requestClient.post<null>(
    `/banner/enable/${encodeURIComponent(bannerId)}`,
  );
}

export function disableBanner(bannerId: string) {
  return requestClient.post<null>(
    `/banner/disable/${encodeURIComponent(bannerId)}`,
  );
}

export function removeBanner(bannerId: string) {
  return requestClient.post<null>(
    `/banner/remove/${encodeURIComponent(bannerId)}`,
  );
}

export function getNewsPage(params?: ContentApi.NewsQuery) {
  return requestClient.post<PageResult<ContentApi.News>>('/news/page', params);
}

export function createNews(data: NewsInput) {
  return requestClient.post<null>('/news/create', data);
}

export function updateNews(newsId: string, data: NewsInput) {
  return requestClient.post<null>(
    `/news/update/${encodeURIComponent(newsId)}`,
    data,
  );
}

export function enableNews(newsId: string) {
  return requestClient.post<null>(`/news/enable/${encodeURIComponent(newsId)}`);
}

export function disableNews(newsId: string) {
  return requestClient.post<null>(
    `/news/disable/${encodeURIComponent(newsId)}`,
  );
}

export function setNewsViewCount(newsId: string, viewCount: string) {
  return requestClient.post<null>(
    `/news/view-count/${encodeURIComponent(newsId)}`,
    { viewCount },
  );
}

export function removeNews(newsId: string) {
  return requestClient.post<null>(`/news/remove/${encodeURIComponent(newsId)}`);
}

export function getAnnouncementPage(params?: PageParams) {
  return requestClient.post<PageResult<ContentApi.Announcement>>(
    '/announcement/page',
    params,
  );
}

export function getAnnouncementInfo(announcementId: string) {
  return requestClient.post<ContentApi.AnnouncementDetail>(
    `/announcement/info/${encodeURIComponent(announcementId)}`,
  );
}

export function searchAnnouncementRecipients(
  dialCode: string,
  phonePrefix: string,
) {
  return requestClient.post<ContentApi.AnnouncementRecipient[]>(
    '/announcement/recipient/search',
    { dialCode, phonePrefix },
  );
}

export function createAnnouncement(data: AnnouncementInput) {
  return requestClient.post<null>('/announcement/create', data);
}

export function updateAnnouncement(
  announcementId: string,
  data: AnnouncementInput,
) {
  return requestClient.post<null>(
    `/announcement/update/${encodeURIComponent(announcementId)}`,
    data,
  );
}

export function enableAnnouncement(announcementId: string) {
  return requestClient.post<null>(
    `/announcement/enable/${encodeURIComponent(announcementId)}`,
  );
}

export function disableAnnouncement(announcementId: string) {
  return requestClient.post<null>(
    `/announcement/disable/${encodeURIComponent(announcementId)}`,
  );
}

export function removeAnnouncement(announcementId: string) {
  return requestClient.post<null>(
    `/announcement/remove/${encodeURIComponent(announcementId)}`,
  );
}

export function getAboutUsInfo() {
  return requestClient.post<ContentApi.BodyVariant[]>('/about-us/info');
}

export function updateAboutUs(data: AboutUsInput) {
  return requestClient.post<null>('/about-us/update', data);
}
