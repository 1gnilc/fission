import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace ProviderCallbackLogApi {
  /** 单次回调投递的诊断结果：已应用、冲突、重复、无效、处理失败或仅记录；不同于支付结果。 */
  export type ProviderCallbackLogResult =
    | 'APPLIED'
    | 'CONFLICT'
    | 'DUPLICATE'
    | 'INVALID'
    | 'PROCESSING_FAILED'
    | 'RECORDED';

  /** 子支付类型：INITIAL 完成父交易，REPEAT 对已完成收款追加支付。 */
  export type PaymentSubTransactionType = 'INITIAL' | 'REPEAT';

  /** 已验证子支付事实的结果：成功或失败。 */
  export type PaymentSubTransactionOutcome = 'FAILED' | 'SUCCEEDED';

  /** 服务商单次 HTTP 回调投递的诊断摘要；重复投递也各自留痕。 */
  export interface ProviderCallbackLog {
    /** 关联子支付的平台入账金额，NGN 十进制字符串，输出至少两位小数；未关联子支付时为 null。 */
    amount: null | string;
    /** 关联子支付的原始服务商金额，NGN 十进制字符串，最多六位有效小数；未关联子支付时为 null。 */
    providerAmount: null | string;
    /** 回调请求的 Content-Type；未提供时为 null。 */
    contentType: null | string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 本次回调应答的 HTTP 状态码，不表示支付成功与否。 */
    httpStatus: number;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 本次回调处理的诊断说明。 */
    message: string;
    /** 关联已验证子支付 ID；未形成或未关联子支付时为 null。 */
    paymentSubTransactionId: null | string;
    /** 服务商支付级编号，不一定等于父交易编号；未关联子支付时为 null。 */
    paymentNo: null | string;
    /** 关联子支付的 INITIAL 或 REPEAT 类型；未关联时为 null。 */
    paymentType: null | PaymentSubTransactionType;
    /** 关联子支付的成功或失败结果；未关联时为 null。 */
    outcome: null | PaymentSubTransactionOutcome;
    /** 本次投递的诊断处理结果，与应答状态及支付事实分别记录。 */
    result: ProviderCallbackLogResult;
    /** 保存的回调正文是否因长度限制被截断。 */
    truncated: boolean;
    /** 平台支付交易编号；用于标识一笔收款交易或一次转账尝试。 */
    transactionNo: string;
  }
}

/** 指定支付交易的回调诊断分页输入；虽然前端类型允许省略编号，服务端实际要求提供有效交易编号。 */
export function getProviderCallbackLogPage(
  data: {
    /** 必需的有效平台支付交易编号；省略会被服务端拒绝。 */
    transactionNo?: string;
  } & PageParams,
) {
  return requestClient.post<
    PageResult<ProviderCallbackLogApi.ProviderCallbackLog>
  >('/provider-callback-log/page', data);
}

/** 按权限读取的单次回调请求正文。 */
export function getProviderCallbackPayload(id: string) {
  return requestClient.post<{
    /** 回调请求的 Content-Type；未提供时为 null。 */
    contentType: null | string;
    /** 回调日志 ID，以十进制字符串传输。 */
    id: string;
    /** 保存的脱敏回调正文，可能因长度限制被截断。 */
    payload: string;
    /** 正文是否已被截断。 */
    truncated: boolean;
  }>(`/provider-callback-log/payload/${encodeURIComponent(id)}`);
}
