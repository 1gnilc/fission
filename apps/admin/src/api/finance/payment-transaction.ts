import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace PaymentTransactionApi {
  /** 支付交易所属业务类型：DEPOSIT 充值，WITHDRAWAL 提现。 */
  export const PaymentTransactionTypes = ['DEPOSIT', 'WITHDRAWAL'] as const;

  /** 支付交易状态：IN_PROGRESS 处理中，COMPLETED 完成，FAILED 失败，CLOSED 关闭；区别于充值或提现业务状态。 */
  export const PaymentTransactionStatuses = [
    'IN_PROGRESS',
    'COMPLETED',
    'FAILED',
    'CLOSED',
  ] as const;

  /** 支付执行操作：COLLECTION 代收，TRANSFER 代付；与交易所属业务类型分别表达。 */
  export const PaymentOperations = ['COLLECTION', 'TRANSFER'] as const;

  /** 服务商执行操作：COLLECTION 收款，TRANSFER 转账。 */
  export type PaymentOperation = (typeof PaymentOperations)[number];

  /** 支付交易状态：进行中、完成、失败或关闭，独立于所属充值或提现状态。 */
  export type PaymentTransactionStatus =
    (typeof PaymentTransactionStatuses)[number];

  /** 支付交易归属业务类型：充值或提现。 */
  export type PaymentTransactionType = (typeof PaymentTransactionTypes)[number];

  /** 按需读取的支付发起请求及响应诊断证据。 */
  export interface PaymentTransactionData {
    /** 保存的发起请求诊断文本；未记录时为 null。 */
    requestData: null | string;
    /** 保存的发起响应诊断文本；未记录时为 null。 */
    responseData: null | string;
  }

  /** 收款交易或单次转账尝试的管理摘要；执行配置来自创建时快照。 */
  export interface PaymentTransaction {
    /** 支付发起金额，NGN 十进制字符串，输出至少两位小数；收款为目标本金，转账为提现净额，不随后续收款累计变化。 */
    amount: string;
    /** SHPay 应用 ID；其他服务商为 null，使用字符串保留整数精度。 */
    appId: null | string;
    /** 支付交易创建时保存的渠道标题快照。 */
    channelTitle: string;
    /** 首次应用最终支付子交易结果的 ISO 8601 UTC 时间；尚未应用时为 null，发起阶段失败也可为空。 */
    completionTime: null | string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 支付交易发起时间，ISO 8601 UTC 时间。 */
    initiatedAt: string;
    /** 服务商执行操作类型：收款或转账。 */
    operation: PaymentOperation;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
    /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
    providerChannelCode: null | string;
    /** 服务商父交易编号；尚未获得时为 null。 */
    providerTransactionNo: null | string;
    /** 所属充值或提现业务记录 ID，以十进制字符串传输。 */
    refId: string;
    /** 该支付交易的执行状态。 */
    status: PaymentTransactionStatus;
    /** 平台支付交易编号；用于标识一笔收款交易或一次转账尝试。 */
    transactionNo: string;
    /** 所属业务记录类型，与 operation 分别表达归属与外部操作。 */
    type: PaymentTransactionType;
  }

  /** 支付交易诊断列表的可选筛选条件。 */
  export interface PaymentTransactionQuery extends PageParams {
    /** 交易发起时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    initiatedFrom?: string;
    /** 交易发起时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    initiatedTo?: string;
    /** 按服务商筛选；省略时不限定。 */
    provider?: PaymentProvider;
    /** 按服务商父交易编号筛选；省略时不限定。 */
    providerTransactionNo?: string;
    /** 按支付交易状态筛选；省略时不限定。 */
    status?: PaymentTransactionStatus;
    /** 按平台交易编号筛选；省略时不限定。 */
    transactionNo?: string;
    /** 按所属业务类型筛选；省略时不限定。 */
    type?: PaymentTransactionType;
  }
}

export function getPaymentTransactionPage(
  data: PaymentTransactionApi.PaymentTransactionQuery,
) {
  return requestClient.post<
    PageResult<PaymentTransactionApi.PaymentTransaction>
  >('/payment-transaction/page', data);
}

export function getPaymentTransactionData(id: string) {
  return requestClient.post<PaymentTransactionApi.PaymentTransactionData>(
    `/payment-transaction/data/${encodeURIComponent(id)}`,
  );
}
