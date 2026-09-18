import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace ImageApi {
  /** 受管图片元数据；只引用已完成上传的 READY 图片。 */
  export interface Image {
    /** 图片大小，单位字节，以十进制整数字符串传输。 */
    contentLength: string;
    /** 图片的 MIME 类型。 */
    contentType: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 受管图片在对象存储中的唯一键。 */
    objectKey: string;
    /** 图片上传状态：PENDING 待确认，READY 已确认可供业务引用。 */
    status: 'PENDING' | 'READY';
    /** 图片访问地址。 */
    url: string;
  }

  /** 服务端签发的临时图片上传凭证，上传后仍需确认图片。 */
  export interface Presign {
    /** 上传签名失效时间，ISO 8601 UTC 时间。 */
    expiresAt: string;
    /** 上传时必须附带的签名请求头。 */
    headers: Record<string, string>;
    /** 预签名上传使用的 HTTP 方法，固定 PUT。 */
    method: 'PUT';
    /** 受管图片在对象存储中的唯一键。 */
    objectKey: string;
    /** 用于直接上传图片的临时签名地址。 */
    uploadUrl: string;
  }
}

/** 申请受管图片直传凭证的输入。 */
export function presignImageUpload(data: {
  /** 待上传文件大小，单位字节，使用安全范围内的整数。 */
  contentLength: number;
  /** 图片的 MIME 类型。 */
  contentType: string;
}) {
  return requestClient.post<ImageApi.Presign>('/image/presign', data);
}

export function finalizeImageUpload(objectKey: string) {
  return requestClient.post<ImageApi.Image>('/image/finalize', { objectKey });
}

export function getImagePage(params?: PageParams) {
  return requestClient.post<PageResult<ImageApi.Image>>('/image/page', params);
}

export function removeImage(id: string) {
  return requestClient.post<null>(`/image/remove/${encodeURIComponent(id)}`);
}
