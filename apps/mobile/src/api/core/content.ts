import type { PageResult } from './customer';

import { requestClient } from '#/api/request';

export namespace ContentApi {
  export interface AboutUsContent {
    body: string;
  }

  export interface NewsPageParams {
    currentPage: number;
    pageSize: number;
  }

  export interface BannerCarouselItem {
    id: string;
    imageUrl: string;
  }

  export interface NewsSummary {
    coverImageUrl: string;
    id: string;
    publicationTime: string;
    title: string;
    viewCount: string;
  }

  export interface NewsDetail extends NewsSummary {
    author: string;
    body: string;
  }

  export interface AnnouncementDetail {
    body: string;
    id: string;
    title: string;
  }

  export interface CustomerSupportSettings {
    supportHours: string;
    telegramBotLink: null | string;
    telegramChannelLink: null | string;
    telegramSupportLink: null | string;
    thirdPartySupportScriptUrl: null | string;
  }
}

export function getCurrentAboutUsContent() {
  return requestClient.post<ContentApi.AboutUsContent | null>(
    '/about-us/current',
  );
}

export function getEnabledBanners() {
  return requestClient.post<ContentApi.BannerCarouselItem[]>(
    '/banner/enabled/list',
  );
}

export function getEnabledNewsPage(params: ContentApi.NewsPageParams) {
  return requestClient.post<PageResult<ContentApi.NewsSummary>>(
    '/news/enabled/page',
    params,
  );
}

export function getEnabledNewsDetail(newsId: string) {
  return requestClient.post<ContentApi.NewsDetail>(
    `/news/enabled/detail/${encodeURIComponent(newsId)}`,
  );
}

export function getApplicableAnnouncements() {
  return requestClient.post<ContentApi.AnnouncementDetail[]>(
    '/announcement/applicable/list',
  );
}

export function getCustomerSupportSettings() {
  return requestClient.post<ContentApi.CustomerSupportSettings>(
    '/content/customer-support',
  );
}
