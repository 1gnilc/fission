import type { PageResult } from '#/api/pagination';

import { requestClient } from '#/api/request';

export namespace ContentApi {
  /** 当前请求语言解析后的关于我们正文，缺少单例时整个查询为 null。 */
  export interface AboutUsContent {
    /** 当前语言的富文本正文。 */
    body: string;
  }

  /** 客户可见新闻的分页输入。 */
  export interface NewsPageParams {
    /** 页码，从 1 开始。 */
    currentPage: number;
    /** 每页记录数。 */
    pageSize: number;
  }

  /** 启用轮播图的客户可见摘要。 */
  export interface BannerCarouselItem {
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 图片访问地址。 */
    imageUrl: string;
  }

  /** 当前请求语言的启用新闻摘要；缺少对应译文时回退英语。 */
  export interface NewsSummary {
    /** 新闻封面访问地址。 */
    coverImageUrl: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 新闻发布时间，ISO 8601 UTC 时间。 */
    publicationTime: string;
    /** 显示标题。 */
    title: string;
    /** 浏览量，以十进制整数字符串传输。 */
    viewCount: string;
  }

  /** 客户可见新闻详情，在摘要上增加作者与正文。 */
  export interface NewsDetail extends NewsSummary {
    /** 新闻作者显示文本。 */
    author: string;
    /** 当前语言的富文本正文。 */
    body: string;
  }

  /** 适用于当前访客的公告内容；匿名访客仅包含全体公告。 */
  export interface AnnouncementDetail {
    /** 当前语言的富文本正文。 */
    body: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 显示标题。 */
    title: string;
  }

  /** 客户可见的客服服务时间与可选联系链接。 */
  export interface CustomerSupportSettings {
    /** 客服服务时间的展示文本。 */
    supportHours: string;
    /** Telegram 机器人地址；未配置时为 null。 */
    telegramBotLink: null | string;
    /** Telegram 频道地址；未配置时为 null。 */
    telegramChannelLink: null | string;
    /** Telegram 人工客服地址；未配置时为 null。 */
    telegramSupportLink: null | string;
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
