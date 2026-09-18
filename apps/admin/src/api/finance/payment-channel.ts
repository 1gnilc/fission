import type { PaymentProvider } from './payment-provider';

import { requestClient } from '#/api/request';

export namespace PaymentChannelApi {
  /** 支付渠道当前配置；影响后续交易，已有交易使用各自快照。 */
  export interface PaymentChannel {
    /** 最近一次成功查询的商户可用余额快照，NGN 十进制字符串，保留外部精度；未查询时为 null，不能据此判定转账资格。 */
    availableBalance: null | string;
    /** 服务商收款发起地址。 */
    collectionEndpoint: string;
    /** 独立的收款查单地址；未配置时为 null。 */
    collectionOrderQueryEndpoint: null | string;
    /** 是否启用。 */
    enabled: boolean;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 服务商分配的商户 ID，字符串保留原始身份；SHPay 要求正整数。 */
    mchId: string;
    /** SHPay 应用 ID；其他服务商为 null，使用字符串保留整数精度。 */
    appId: null | string;
    /** 当前渠道排序优先级，数值越大越靠前，相同值按渠道 ID 排序。 */
    priority: number;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
    /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
    providerChannelCode: null | string;
    /** 显示标题。 */
    title: string;
    /** 服务商转账发起地址。 */
    transferEndpoint: string;
    /** 独立的转账查单地址；未配置时为 null。 */
    transferOrderQueryEndpoint: null | string;
    /** 独立的商户余额查询地址；未配置时为 null。 */
    mchBalanceQueryEndpoint: null | string;
  }

  /** 支付渠道创建或更新输入；查询能力独立配置，敏感密钥不会从读取结果回填。 */
  export type PaymentChannelInput = {
    /** SHPay 必填的正整数应用 ID 字符串；其他服务商省略或传 null。 */
    appId?: null | string;
    /** 收款查询独立密钥；首次启用地址时必填，已有查询配置时空白保留原值，清空地址时须空白。 */
    collectionOrderQuerySecret?: string;
    /** 收款发起密钥；创建时必填，更新时省略或空白保留原值。 */
    collectionSecret?: string;
    /** 商户余额查询独立密钥；首次启用地址时必填，已有查询配置时空白保留原值，清空地址时须空白。 */
    mchBalanceQuerySecret?: string;
    /** 非 SHPay 服务商必填的渠道编码；SHPay 省略或传 null。 */
    providerChannelCode?: null | string;
    /** 转账查询独立密钥；首次启用地址时必填，已有查询配置时空白保留原值，清空地址时须空白。 */
    transferOrderQuerySecret?: string;
    /** 转账发起密钥；创建时必填，更新时省略或空白保留原值。 */
    transferSecret?: string;
  } & Omit<
    PaymentChannel,
    'appId' | 'availableBalance' | 'id' | 'providerChannelCode'
  >;

  /** 显式查询服务商商户余额的结果；与客户余额独立。 */
  export interface MchBalanceQueryResult {
    /** 服务商商户可用金额，NGN 十进制字符串，保留外部精度。 */
    availableAmount: string;
    /** 服务商商户冻结金额，NGN 十进制字符串；服务商未提供时为 null。 */
    frozenAmount: null | string;
    /** 本次服务商查询时间，ISO 8601 UTC 时间。 */
    queriedAt: string;
    /** 服务商商户总金额，NGN 十进制字符串；服务商未提供时为 null。 */
    totalAmount: null | string;
  }
}

export function getPaymentChannels() {
  return requestClient.post<PaymentChannelApi.PaymentChannel[]>(
    '/payment-channel/list',
  );
}

export function getPaymentChannel(id: string) {
  return requestClient.post<PaymentChannelApi.PaymentChannel>(
    `/payment-channel/info/${encodeURIComponent(id)}`,
  );
}

export function createPaymentChannel(
  data: PaymentChannelApi.PaymentChannelInput,
) {
  return requestClient.post<string>('/payment-channel/create', data);
}

export function updatePaymentChannel(
  id: string,
  data: PaymentChannelApi.PaymentChannelInput,
) {
  return requestClient.post<null>(
    `/payment-channel/update/${encodeURIComponent(id)}`,
    data,
  );
}

export function queryPaymentChannelMchBalance(id: string) {
  return requestClient.post<PaymentChannelApi.MchBalanceQueryResult>(
    `/payment-channel/query-mch-balance/${encodeURIComponent(id)}`,
  );
}
