import type { PaymentProvider } from './payment-provider';

import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace WithdrawalApi {
  /** 支付完成事实来源：ADMIN 为人工对账，PROVIDER 为服务商已验证结果。 */
  export type PaymentCompletionSource = 'ADMIN' | 'PROVIDER';

  /** 服务商查单归一化状态；查询本身不会改变提现或转账尝试状态。 */
  export type TransferOrderStatus =
    | 'ACCEPTED'
    | 'FAILED'
    | 'PROCESSING'
    | 'REJECTED'
    | 'SUCCEEDED';

  /**
   * 提现业务状态协议值。
   * PENDING 待审核；APPROVED 审核通过；TRANSFER_INITIATING 发起结果尚待确定；TRANSFERRING 等待代付结果；TRANSFER_RETRY_PENDING 等待后续尝试；REJECTED 已拒绝；PAID 已支付；TRANSFER_FAILED 已最终终止并释放占用。
   */
  export const WithdrawalStatuses = [
    'PENDING',
    'APPROVED',
    'TRANSFER_INITIATING',
    'TRANSFERRING',
    'TRANSFER_RETRY_PENDING',
    'REJECTED',
    'PAID',
    'TRANSFER_FAILED',
  ] as const;
  /** 提现业务状态，涵盖待审核、批准、发起中、转账中、待重试及最终结果；与支付交易状态不同。 */
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];
  /** 当前管理员可处理的非最终提现数量。 */
  export interface WithdrawalPendingCount {
    /** 待审核、已批准、发起中、转账中和待重试提现总数，十进制整数字符串。 */
    count: string;
  }

  /** 管理员提现记录；收款人保存于提现自身快照，执行字段优先取进行中转账尝试，否则取最新尝试。 */
  export interface WithdrawalRecord {
    /** 提现收款人姓名快照；管理员可单独审计替换，不随已保存账户自动变化。 */
    accountHolder: string;
    /** 提现收款银行账号快照，字符串保留前导零。 */
    accountNumber: string;
    /** 提交时冻结的完整申请金额，整 NGN 金额，以十进制字符串传输，包含手续费。 */
    amount: string;
    /** 提现收款银行名称快照；缺少快照时为 null。 */
    bankName: null | string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 客户 ID，以十进制字符串传输。 */
    customerId: string;
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode: string;
    /** 当前转账尝试的错误说明；尚未发起或没有错误时为 null。 */
    errorMsg: null | string;
    /** 提现手续费快照，整 NGN 金额，以十进制字符串传输；申请金额按费率计算后 HALF_UP 舍入。 */
    fee: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 实际转账金额，整 NGN 金额，以十进制字符串传输，等于提现申请金额减手续费。 */
    netAmount: string;
    /** 客户昵称。 */
    nickname: string;
    /** 支付完成时间，ISO 8601 UTC 时间；尚未完成时为 null。 */
    paidTime: null | string;
    /** 提现收款银行 ID 快照，以十进制字符串传输。 */
    paymentBankId: string;
    /** 当前转账尝试的渠道 ID；尚未发起尝试时为 null。 */
    paymentChannelId: null | string;
    /** 当前转账尝试的渠道标题快照；尚未发起尝试时为 null。 */
    channelTitle: null | string;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone: string;
    /** 当前转账尝试的服务商；尚未发起尝试时为 null。 */
    provider: null | PaymentProvider;
    /** 当前转账尝试的服务商渠道编码快照；尚未发起或使用 SHPay 时为 null。 */
    providerChannelCode: null | string;
    /** 当前转账尝试的支付交易编号；尚未发起尝试时为 null。 */
    transactionNo: null | string;
    /** 审核拒绝原因；未被审核拒绝时为 null。 */
    rejectionReason: null | string;
    /** 内部操作备注；未填写时为 null。 */
    remark: null | string;
    /** 提现审核时间，ISO 8601 UTC 时间；尚未审核时为 null。 */
    reviewTime: null | string;
    /** 提现业务状态，不等同于当前转账尝试的支付交易状态。 */
    status: WithdrawalStatus;
    /** 失败后终止继续转账的不可变原因；未终止时为 null。 */
    terminationReason: null | string;
  }

  /** 一次转账尝试的支付交易快照与完成证据；一笔提现可顺序产生多次尝试。 */
  export interface TransferAttempt {
    /** 该尝试的实际转账金额，整 NGN 金额，以十进制字符串传输，等于提现申请金额减手续费。 */
    amount: string;
    /** SHPay 应用 ID；其他服务商为 null，使用字符串保留整数精度。 */
    appId: null | string;
    /** 交易快照中的服务商通知地址，接收后台回调。 */
    callbackUrl: string;
    /** 支付交易创建时保存的渠道标题快照。 */
    channelTitle: string;
    /** 人工对账操作者的授权主体 ID（az_user.id）；非人工完成或尚未完成时为 null。 */
    completionAdminId: null | string;
    /** 支付完成时保留的人工对账说明；未填写时为 null。 */
    completionReason: null | string;
    /** 最终支付子交易结果的应用来源；尚未应用时为 null，发起阶段失败也可为空。 */
    completionSource: null | PaymentCompletionSource;
    /** 首次应用最终支付子交易结果的 ISO 8601 UTC 时间；尚未应用时为 null，发起阶段失败也可为空。 */
    completionTime: null | string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 支付执行错误说明；没有错误时为 null。 */
    errorMsg: null | string;
    /** 本次转账尝试对应的支付交易 ID，以十进制字符串传输。 */
    id: string;
    /** 支付交易发起时间，ISO 8601 UTC 时间。 */
    initiatedAt: string;
    /** 支付渠道 ID，以十进制字符串传输。 */
    paymentChannelId: string;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
    /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
    providerChannelCode: null | string;
    /** 服务商父交易编号；尚未获得时为 null。 */
    providerTransactionNo: null | string;
    /** 本次支付交易状态：进行中、已完成或失败；不代替提现业务状态。 */
    status: 'COMPLETED' | 'FAILED' | 'IN_PROGRESS';
    /** 本次尝试独有的商户交易编号；同一次尝试的发起重试复用该编号。 */
    transactionNo: string;
    /** 最后修改时间，ISO 8601 UTC 时间；尚未修改时为 null。 */
    updateTime: null | string;
  }

  /** 当前可用于指定提现的转账渠道选项；按银行路由支持与启用状态筛选。 */
  export interface TransferChannelOption {
    /** 当前候选支付渠道 ID，以十进制字符串传输。 */
    id: string;
    /** 支付服务商协议标识。 */
    provider: PaymentProvider;
    /** 服务商侧渠道编码；SHPay 不使用该字段，值为 null。 */
    providerChannelCode: null | string;
    /** 当前渠道显示标题，不是历史交易快照。 */
    title: string;
  }

  /** 转账尝试发起结果；服务商接收请求不表示最终支付成功。 */
  export interface TransferInitiation {
    /** 服务商返回的本次尝试父交易编号。 */
    providerTransactionNo: string;
    /** 刚发起或重试的目标转账尝试编号。 */
    transactionNo: string;
  }

  /** 指定转账尝试的服务商只读查单结果，供人工核对。 */
  export interface TransferOrderQueryResult {
    /** 服务商返回的父交易编号。 */
    providerTransactionNo: string;
    /** 本次服务商查询时间，ISO 8601 UTC 时间。 */
    queriedAt: string;
    /** 服务商查单归一化状态，不自动推进平台提现状态。 */
    status: TransferOrderStatus;
    /** 服务商查询返回的原始转账金额，NGN 十进制字符串，保留外部精度。 */
    transferAmount: string;
  }

  /** 提现列表的可选筛选条件；时间使用包含起止瞬间的 UTC 闭区间。 */
  export interface WithdrawalQuery extends PageParams {
    /** 金额上限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
    amountMax?: string;
    /** 金额下限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
    amountMin?: string;
    /** 提现申请时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    appliedFrom?: string;
    /** 提现申请时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    appliedTo?: string;
    /** 按客户电话区号筛选；省略时不限定。 */
    dialCode?: string;
    /** 支付时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    paidFrom?: string;
    /** 支付时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    paidTo?: string;
    /** 按客户本地手机号筛选；省略时不限定。 */
    phone?: string;
    /** 审核时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    reviewedFrom?: string;
    /** 审核时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    reviewedTo?: string;
    /** 按提现业务状态筛选；省略时不限定。 */
    status?: WithdrawalStatus;
    /** 按转账尝试交易编号筛选；省略时不限定。 */
    transactionNo?: string;
  }

  /** 提现详情及历次转账尝试，继承列表记录的当前状态与收款人快照。 */
  export interface WithdrawalDetail extends WithdrawalRecord {
    /** 该提现历次转账尝试及各自的不可变渠道配置快照。 */
    transferAttempts: TransferAttempt[];
  }
}

export function getAdminWithdrawalPage(data: WithdrawalApi.WithdrawalQuery) {
  return requestClient.post<PageResult<WithdrawalApi.WithdrawalRecord>>(
    '/withdrawal-admin/page',
    data,
  );
}

export function getAdminWithdrawalPendingCount(signal: AbortSignal) {
  return requestClient.post<WithdrawalApi.WithdrawalPendingCount>(
    '/withdrawal-admin/pending-count',
    undefined,
    { showErrorMessage: false, signal },
  );
}

export function getAdminWithdrawalDetail(id: string) {
  return requestClient.post<WithdrawalApi.WithdrawalDetail>(
    `/withdrawal-admin/info/${encodeURIComponent(id)}`,
  );
}

export function getWithdrawalTransferChannels(id: string) {
  return requestClient.post<WithdrawalApi.TransferChannelOption[]>(
    `/withdrawal-admin/transfer-channels/${encodeURIComponent(id)}`,
  );
}

export function approveWithdrawal(id: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/approve/${encodeURIComponent(id)}`,
  );
}

export function rejectWithdrawal(id: string, reason: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/reject/${encodeURIComponent(id)}`,
    { reason },
  );
}

export function initiateWithdrawalTransfer(
  id: string,
  paymentChannelId: string,
) {
  return requestClient.post<WithdrawalApi.TransferInitiation>(
    `/withdrawal-admin/initiate-transfer/${encodeURIComponent(id)}`,
    { paymentChannelId },
  );
}

export function retryWithdrawalTransfer(
  id: string,
  expectedTransactionNo: string,
) {
  return requestClient.post<WithdrawalApi.TransferInitiation>(
    `/withdrawal-admin/retry-transfer/${encodeURIComponent(id)}`,
    { expectedTransactionNo },
  );
}

export function queryAdminWithdrawalTransferOrder(transactionNo: string) {
  return requestClient.post<WithdrawalApi.TransferOrderQueryResult>(
    `/withdrawal-admin/query-transfer-order/${encodeURIComponent(transactionNo)}`,
  );
}

export function confirmWithdrawalTransferAcknowledged(
  id: string,
  expectedTransactionNo: string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-acknowledged/${encodeURIComponent(id)}`,
    { expectedTransactionNo },
  );
}

export function confirmWithdrawalTransferSucceeded(
  id: string,
  expectedTransactionNo: string,
  reason: null | string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-succeeded/${encodeURIComponent(id)}`,
    { expectedTransactionNo, reason },
  );
}

export function confirmWithdrawalTransferFailed(
  id: string,
  expectedTransactionNo: string,
  reason: null | string,
) {
  return requestClient.post<null>(
    `/withdrawal-admin/confirm-transfer-failed/${encodeURIComponent(id)}`,
    { expectedTransactionNo, reason },
  );
}

export function terminateWithdrawalTransfer(id: string, reason: string) {
  return requestClient.post<null>(
    `/withdrawal-admin/terminate-transfer/${encodeURIComponent(id)}`,
    { reason },
  );
}

/** 管理员替换单笔提现收款人快照的输入；不更改客户已保存的提现账户。 */
export function updateWithdrawalRecipient(
  id: string,
  data: {
    /** 银行账户持有人姓名。 */
    accountHolder: string;
    /** 银行账号，使用字符串保留前导零；与银行 ID 共同构成账户身份。 */
    accountNumber: string;
    /** 支付银行 ID，以十进制字符串传输。 */
    paymentBankId: string;
    /** 本次收款人替换的可选审计说明；未填写传 null。 */
    reason: null | string;
  },
) {
  return requestClient.post<null>(
    `/withdrawal-admin/recipient/${encodeURIComponent(id)}`,
    data,
  );
}

export function updateWithdrawalRemark(id: string, remark: null | string) {
  return requestClient.post<null>(
    `/withdrawal-admin/remark/${encodeURIComponent(id)}`,
    { remark },
  );
}
