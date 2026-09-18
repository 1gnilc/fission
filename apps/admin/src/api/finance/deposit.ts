import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace DepositApi {
  /** 充值首次完成的来源：PROVIDER 渠道付款，ADMIN 管理员人工确认；后续付款不改变首次完成来源。 */
  export const DepositSources = ['PROVIDER', 'ADMIN'] as const;

  /** 充值状态协议值：PENDING 待支付，PAID 已支付，CANCELLED 已取消；与累计入账是否达到本金分别判断。 */
  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;

  /** 充值首次支付完成来源：服务商已验证支付或管理员人工完成。 */
  export type DepositSource = (typeof DepositSources)[number];

  /** 充值业务状态：待支付、已支付或已取消；返回收银台不代表已支付。 */
  export type DepositStatus = (typeof DepositStatuses)[number];

  /** 管理员充值列表记录；本金和赠金保留档位快照，金额累计按入账口径。 */
  export interface Deposit {
    /** SHPay 应用 ID；其他服务商为 null，使用字符串保留整数精度。 */
    appId: null | string;
    /** 支付交易创建时保存的渠道标题快照。 */
    channelTitle: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 累计实际到账金额，NGN 十进制字符串，输出至少两位小数，等于已入账收款加已获得的赠金。 */
    credit: string;
    /** 客户 ID，以十进制字符串传输。 */
    customerId: string;
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode: string;
    /** 充值档位赠金快照，NGN 十进制字符串，输出至少两位小数；达到目标金额时最多入账一次。 */
    gift: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 客户昵称。 */
    nickname: string;
    /** 支付渠道 ID，以十进制字符串传输。 */
    paymentChannelId: string;
    /** 支付完成时间，ISO 8601 UTC 时间；尚未完成时为 null。 */
    paidTime: null | string;
    /** 累计成功收款的入账金额，NGN 十进制字符串，输出至少两位小数，不含赠金。 */
    paidAmount: string;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone: string;
    /** 充值档位目标金额快照，NGN 十进制字符串，输出至少两位小数，用于判断赠金门槛，不限制实际收款。 */
    principal: string;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
    /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
    providerChannelCode: null | string;
    /** 首次支付完成的事实来源；尚未完成时为 null。 */
    source: DepositSource | null;
    /** 充值业务状态；REPEAT 收款只增加金额，不重新改变父记录状态。 */
    status: DepositStatus;
    /** 该充值所属收款支付交易的平台编号；后续续付及重复收款仍关联同一父交易。 */
    transactionNo: string;
  }

  /** 充值支付交易的发起、跳转及完成证据详情。 */
  export interface DepositDetail {
    /** 交易快照中的服务商通知地址，接收后台回调。 */
    callbackUrl: string;
    /** 已有收银台地址；没有可用地址时为 null。 */
    checkoutUrl: null | string;
    /** 交易快照中的收银台返回地址，用于客户浏览器跳转。 */
    collectionRedirectUrl: string;
    /** 支付完成时保留的人工对账说明；未填写时为 null。 */
    completionReason: null | string;
    /** 所属收款支付交易 ID，以十进制字符串传输。 */
    paymentTransactionId: string;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
    /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
    providerChannelCode: null | string;
    /** 服务商父交易编号；尚未获得时为 null。 */
    providerTransactionNo: null | string;
    /** 收款父交易状态：进行中、已完成或已关闭。 */
    transactionStatus: 'CLOSED' | 'COMPLETED' | 'IN_PROGRESS';
  }

  /** 管理员充值分页筛选条件；时间为包含起止瞬间的 UTC 闭区间。 */
  export interface DepositQuery extends PageParams {
    /** 按支付渠道 ID 筛选；省略时不限定。 */
    paymentChannelId?: string;
    /** 创建时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    createdFrom?: string;
    /** 创建时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    createdTo?: string;
    /** 按客户电话区号筛选；省略时不限定。 */
    dialCode?: string;
    /** 支付时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    paidFrom?: string;
    /** 支付时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    paidTo?: string;
    /** 按客户本地手机号筛选；省略时不限定。 */
    phone?: string;
    /** 充值目标金额上限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
    principalMax?: string;
    /** 充值目标金额下限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
    principalMin?: string;
    /** 按首次完成来源筛选；省略时不限定。 */
    source?: DepositSource;
    /** 按充值业务状态筛选；省略时不限定。 */
    status?: DepositStatus;
    /** 按收款父交易编号筛选；省略时不限定。 */
    transactionNo?: string;
  }

  /** 服务商收款查单状态：未支付、成功或失败；不会自行改变平台支付状态。 */
  export type CollectionOrderStatus = 'FAILED' | 'SUCCEEDED' | 'UNPAID';

  /** 服务商收款只读查询结果，保留服务商金额精度供对账。 */
  export interface CollectionOrderQueryResult {
    /** 服务商查询返回的原始订单金额，NGN 十进制字符串，保留外部精度。 */
    originalAmount: string;
    /** 服务商查询返回的已付金额，NGN 十进制字符串，保留外部精度；不是平台累计入账金额。 */
    paidAmount: string;
    /** 服务商父交易编号。 */
    providerTransactionNo: string;
    /** 本次服务商查询时间，ISO 8601 UTC 时间。 */
    queriedAt: string;
    /** 服务商查单归一化状态。 */
    status: CollectionOrderStatus;
  }
}

export function getAdminDepositPage(data: DepositApi.DepositQuery) {
  return requestClient.post<PageResult<DepositApi.Deposit>>(
    '/deposit-admin/page',
    data,
  );
}

export function getAdminDepositDetail(transactionNo: string) {
  return requestClient.post<DepositApi.DepositDetail>(
    `/deposit-admin/info/${encodeURIComponent(transactionNo)}`,
  );
}

export function completeAdminDeposit(
  transactionNo: string,
  providerAmount: string,
  reason: string,
) {
  return requestClient.post<null>(
    `/deposit-admin/complete/${encodeURIComponent(transactionNo)}`,
    { providerAmount, reason },
  );
}

export function queryAdminDepositOrder(transactionNo: string) {
  return requestClient.post<DepositApi.CollectionOrderQueryResult>(
    `/deposit-admin/query-order/${encodeURIComponent(transactionNo)}`,
  );
}
