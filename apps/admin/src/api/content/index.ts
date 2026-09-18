import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace ContentApi {
  /** 内容支持的语言：英语、豪萨语和约鲁巴语；英语内容必填，其他语言缺少时回退英语。 */
  export const Locales = ['en-US', 'ha-NG', 'yo-NG'] as const;
  /** 编辑内容支持的语言标识；英语为必备版本。 */
  export type Locale = (typeof Locales)[number];

  /** 公告范围：ALL_CUSTOMERS 对所有访客可见，SPECIFIC_CUSTOMERS 仅对明确指定的客户可见。 */
  export const AnnouncementScopes = [
    'ALL_CUSTOMERS',
    'SPECIFIC_CUSTOMERS',
  ] as const;
  /** 定向公告最多允许指定的客户人数，包含前后端共同执行的上限。 */
  export const AnnouncementRecipientLimit = 1000;
  /** 公告受众范围：ALL_CUSTOMERS 为全体，SPECIFIC_CUSTOMERS 为指定客户。 */
  export type AnnouncementScope = (typeof AnnouncementScopes)[number];

  /** 一种语言的富文本正文。 */
  export interface BodyVariant {
    /** 当前语言的富文本正文。 */
    body: string;
    /** 内容语言标识。 */
    locale: Locale;
  }

  /** 一种语言的标题和富文本正文。 */
  export interface Variant extends BodyVariant {
    /** 显示标题。 */
    title: string;
  }

  /** 管理员查看的轮播图记录。 */
  export interface Banner {
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 是否启用。 */
    enabled: boolean;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 受管图片对象键。 */
    imageObjectKey: string;
    /** 图片访问地址。 */
    imageUrl: string;
    /** 显示顺序，数值越小越靠前。 */
    sort: number;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime?: null | string;
  }

  /** 管理员查看的新闻资料及全部语言版本。 */
  export interface News {
    /** 新闻封面受管图片对象键。 */
    coverImageObjectKey: string;
    /** 新闻封面访问地址。 */
    coverImageUrl: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 是否启用。 */
    enabled: boolean;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 新闻发布时间，ISO 8601 UTC 时间。 */
    publicationTime: string;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime?: null | string;
    /** 多语言内容；英语必填，未提供的 Hausa、Yoruba 显示时回退到英语。 */
    variants: Variant[];
    /** 浏览量，以十进制整数字符串传输。 */
    viewCount: string;
  }

  /** 新闻分页筛选条件；时间范围使用包含起止瞬间的 UTC 时间。 */
  export interface NewsQuery extends PageParams {
    /** 按新闻启用状态筛选；省略时不限定。 */
    enabled?: boolean;
    /** 新闻发布时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    publicationTimeFrom?: string;
    /** 新闻发布时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    publicationTimeTo?: string;
    /** 按新闻标题筛选；省略时不限定。 */
    title?: string;
  }

  /** 管理员查看的公告摘要；发布时间反映最近一次启用。 */
  export interface Announcement {
    /** 公告受众范围：全体客户或指定客户集合。 */
    scope: AnnouncementScope;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 是否启用。 */
    enabled: boolean;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 最近一次启用公告的时间，ISO 8601 UTC 时间；尚未启用时为 null。 */
    publishedAt: null | string;
    /** 明确指定的公告接收客户数量。 */
    recipientCount: number;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime?: null | string;
    /** 多语言内容；英语必填，未提供的 Hausa、Yoruba 显示时回退到英语。 */
    variants: Variant[];
  }

  /** 公告选择器中的客户身份；用于有界手机号前缀检索。 */
  export interface AnnouncementRecipient {
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone: string;
  }

  /** 公告编辑详情及显式指定的接收客户。 */
  export interface AnnouncementDetail {
    /** 公告受众范围：全体客户或指定客户集合。 */
    scope: AnnouncementScope;
    /** 是否启用。 */
    enabled: boolean;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 显式指定的接收客户列表。 */
    recipients: AnnouncementRecipient[];
    /** 多语言内容；英语必填，未提供的 Hausa、Yoruba 显示时回退到英语。 */
    variants: Variant[];
  }
}

/** 轮播图创建或更新输入；沿用图片对象键及显示顺序契约。 */
export type BannerInput = Pick<ContentApi.Banner, 'imageObjectKey' | 'sort'>;
/** 新闻创建或更新输入；包含封面、发布时间和语言版本。 */
export type NewsInput = Pick<
  ContentApi.News,
  'coverImageObjectKey' | 'publicationTime' | 'variants'
>;
/** 公告创建或更新输入；启用期间不能改变受众范围。 */
export type AnnouncementInput = {
  /** 指定接收客户 ID 列表；全体公告为空，定向公告要求 1–1000 个不同客户。 */
  recipientIds: string[];
} & Pick<
  ContentApi.Announcement,
  'scope' | 'variants'
>;
/** 关于我们单例内容的全部语言版本。 */
export interface AboutUsInput {
  /** 多语言内容；英语必填，未提供的 Hausa、Yoruba 显示时回退到英语。 */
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
