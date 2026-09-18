import type { Weekday } from './schedule';

import type { PageResult } from '#/api/pagination';

import { requestClient } from '#/api/request';

export namespace FinanceApi {
  /** 充值状态协议值：PENDING 待支付，PAID 已支付，CANCELLED 已取消；与累计入账是否达到本金分别判断。 */
  export const DepositStatuses = ['PENDING', 'PAID', 'CANCELLED'] as const;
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
  /** 客户余额变动方向：INCOME 增加可用余额，EXPENSE 减少可用余额；金额字段自身始终取正值。 */
  export const LedgerDirections = ['INCOME', 'EXPENSE'] as const;
  /**
   * 客户余额流水的稳定业务分类；收支方向由分类决定，金额自身为正值。
   *
   * - COMPANY_REWARD：公司奖励入账。
   * - DEPOSIT：成功代收的平台入账金额，不含赠金。
   * - DEPOSIT_GIFT：达到充值本金门槛后的赠金入账。
   * - WITHDRAWAL_HOLD：提交提现时扣减可用余额，金额为申请全额。
   * - WITHDRAWAL_RELEASE：拒绝或最终终止提现时一次性返还占用余额。
   * - PENALTY：罚款扣减余额。
   * - REGISTRATION_GIFT：客户成功注册的一次性赠金。
   * - WORK_EARNING：工作收益入账类型。
   * - REFERRAL_LEVEL_REWARD：按推荐层级计算的奖励入账。
   * - REFERRAL_TIER_REWARD：按直接推荐人当前等级计算的奖励入账。
   * - PRODUCT_PURCHASE：购买收益产品时扣减客户余额。
   * - PRODUCT_EARNING_TRANSFER：产品收益从订单收益余额转入客户可用余额。
   */
  export const LedgerTypes = [
    'COMPANY_REWARD',
    'DEPOSIT',
    'DEPOSIT_GIFT',
    'WITHDRAWAL_HOLD',
    'WITHDRAWAL_RELEASE',
    'PENALTY',
    'REGISTRATION_GIFT',
    'WORK_EARNING',
    'REFERRAL_LEVEL_REWARD',
    'REFERRAL_TIER_REWARD',
    'PRODUCT_PURCHASE',
    'PRODUCT_EARNING_TRANSFER',
  ] as const;

  /** 充值状态：待支付、已支付或已取消；浏览器返回不建立支付事实。 */
  export type DepositStatus = (typeof DepositStatuses)[number];
  /** 提现业务状态，区分审核、转账、重试和最终结果。 */
  export type WithdrawalStatus = (typeof WithdrawalStatuses)[number];
  /** 可用余额方向：INCOME 增加，EXPENSE 扣减。 */
  export type LedgerDirection = (typeof LedgerDirections)[number];
  /** 客户余额流水的业务来源类型。 */
  export type LedgerType = (typeof LedgerTypes)[number];

  /** 客户可选择的充值渠道摘要。 */
  export interface PaymentChannel {
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 当前可用充值渠道标题。 */
    title: string;
  }

  /** 当前可选充值档位及匹配的可用渠道。 */
  export interface DepositAmount {
    /** 充值目标金额，NGN 十进制字符串，输出至少两位小数；作为赠金门槛，不限制实际收款。 */
    amount: string;
    /** 该档位下可选择的启用充值渠道。 */
    channels: PaymentChannel[];
    /** 当前充值档位的赠金配置，NGN 十进制字符串，输出至少两位小数；创建充值时才固化为该充值的快照。 */
    gift: string;
  }

  /** 充值页面可选档位与渠道目录。 */
  export interface DepositCatalog {
    /** 可选择的充值金额档位列表。 */
    amounts: DepositAmount[];
  }

  /** 当前客户充值记录；金额按累计入账口径计算。 */
  export interface Deposit {
    /** 累计入账仍未达到本金、父交易未关闭且未失败并已有收银台地址时为 true；已 PAID 但未足额也可继续，复用原地址。 */
    canContinue: boolean;
    /** 支付交易创建时保存的渠道标题快照。 */
    channelTitle: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 累计实际到账金额，NGN 十进制字符串，输出至少两位小数，等于已入账收款加已获得的赠金。 */
    credit: string;
    /** 充值档位赠金快照，NGN 十进制字符串，输出至少两位小数；达到目标金额时最多入账一次。 */
    gift: string;
    /** 支付完成时间，ISO 8601 UTC 时间；尚未完成时为 null。 */
    paidTime: null | string;
    /** 累计成功收款的入账金额，NGN 十进制字符串，输出至少两位小数，不含赠金。 */
    paidAmount: string;
    /** 充值档位目标金额快照，NGN 十进制字符串，输出至少两位小数，用于判断赠金门槛，不限制实际收款。 */
    principal: string;
    /** 充值业务状态；REPEAT 支付只增加金额。 */
    status: DepositStatus;
    /** 该充值所属收款支付交易的平台编号；后续续付及重复收款仍关联同一父交易。 */
    transactionNo: string;
  }

  /** 新建充值的支付发起结果；状态与可选收银台地址共同决定后续动作。 */
  export interface DepositInitiation {
    /** 收银台跳转地址；没有可用地址时省略。 */
    checkoutUrl?: string;
    /** 本次返回时的充值业务状态。 */
    status: DepositStatus;
    /** 该充值所属收款支付交易的平台编号；后续续付及重复收款仍关联同一父交易。 */
    transactionNo: string;
  }

  /** 当前启用、可绑定的支付银行摘要。 */
  export interface PaymentBank {
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 银行显示名称。 */
    name: string;
  }

  /** 当前客户保存的唯一提现银行账户；未绑定时整个查询返回 null。 */
  export interface WithdrawalAccount {
    /** 银行账户持有人姓名。 */
    accountHolder: string;
    /** 银行账号，使用字符串保留前导零；与银行 ID 共同构成账户身份。 */
    accountNumber: string;
    /** 保存的银行仍存在且启用时为 true；否则不可用于新提现。 */
    available: boolean;
    /** 当前支付银行名称；银行不存在时为 null。 */
    bankName: null | string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 支付银行 ID，以十进制字符串传输。 */
    paymentBankId: string;
  }

  /** 当前提现金额、费率和提交时间窗口的客户可见配置。 */
  export interface WithdrawalConfig {
    /** 处于当前提现上下限范围内的可选整 NGN 金额，均为十进制字符串。 */
    amounts: string[];
    /** 提现手续费率，百分数的十进制字符串，例如 1.00 表示 1%。 */
    feeRate: string;
    /** 允许提交的最大提现金额，整 NGN 金额，以十进制字符串传输。 */
    maxAmount: string;
    /** 允许提交的最小提现金额，整 NGN 金额，以十进制字符串传输。 */
    minAmount: string;
    /** 服务端计算的当前瞬间是否处于允许提交时段，不代表余额、账户或购买资格均满足。 */
    submissionAllowed: boolean;
    /** 允许提交提现的结束时间，提现窗口配置时区中的本地时刻。 */
    submissionEnd: string;
    /** 允许提交提现的开始时间，提现窗口配置时区中的本地时刻。 */
    submissionStart: string;
    /** 允许提交提现的星期集合；按提现提交窗口配置的时区判断。 */
    submissionWeekdays: Weekday[];
    /** 是否限制提现提交的星期和时段。 */
    submissionWindowEnabled: boolean;
  }

  /** 当前客户的提现记录；收款人保存在提现自身快照中，并可在允许状态由管理员审计变更。 */
  export interface Withdrawal {
    /** 本笔提现的银行账户持有人快照。 */
    accountHolder: string;
    /** 本笔提现的银行账号快照，保留前导零。 */
    accountNumber: string;
    /** 提交时冻结的完整申请金额，整 NGN 金额，以十进制字符串传输，包含手续费。 */
    amount: string;
    /** 本笔提现的银行名称快照。 */
    bankName: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 提现手续费快照，整 NGN 金额，以十进制字符串传输；申请金额按费率计算后 HALF_UP 舍入。 */
    fee: string;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 实际转账金额，整 NGN 金额，以十进制字符串传输，等于提现申请金额减手续费。 */
    netAmount: string;
    /** 支付完成时间，ISO 8601 UTC 时间；尚未完成时为 null。 */
    paidTime: null | string;
    /** 支付银行 ID，以十进制字符串传输。 */
    paymentBankId: string;
    /** 审核拒绝原因；未被审核拒绝时为 null。 */
    rejectionReason: null | string;
    /** 提现审核时间，ISO 8601 UTC 时间；尚未审核时为 null。 */
    reviewTime: null | string;
    /** 提现业务状态，与支付交易状态不同。 */
    status: WithdrawalStatus;
  }

  /** 客户可用余额的不可变变动证据。 */
  export interface LedgerEntry {
    /** 本次变动的正数绝对值，NGN 十进制字符串，输出至少两位小数，增减由 direction 表达。 */
    amount: string;
    /** 变动后可用余额，NGN 十进制字符串，输出至少两位小数。 */
    balanceAfter: string;
    /** 变动前可用余额，NGN 十进制字符串，输出至少两位小数。 */
    balanceBefore: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 余额变动方向：INCOME 增加，EXPENSE 扣减。 */
    direction: LedgerDirection;
    /** 本次余额变动的业务类型。 */
    type: LedgerType;
  }

  /** 当前客户余额流水的分页及可选业务筛选。 */
  export interface LedgerQuery {
    /** 页码，从 1 开始。 */
    currentPage: number;
    /** 余额方向筛选；省略时不限定。 */
    direction?: LedgerDirection;
    /** 每页记录数。 */
    pageSize: number;
    /** 流水业务类型筛选；省略时不限定。 */
    type?: LedgerType;
  }
}

export function getDepositCatalog() {
  return requestClient.post<FinanceApi.DepositCatalog>('/deposit/catalog');
}

/** 客户创建充值的输入；金额必须匹配可用充值档位和渠道。 */
export function initiateDeposit(data: {
  /** 所选充值目标金额，NGN 十进制字符串，最多两位有效小数。 */
  amount: string;
  /** 支付渠道 ID，以十进制字符串传输。 */
  paymentChannelId: string;
  /** 收银台返回客户页面的绝对 URL，其来源必须在服务端白名单内。 */
  redirectUrl: string;
}) {
  return requestClient.post<FinanceApi.DepositInitiation>(
    '/deposit/initiate',
    data,
  );
}

export function getDepositPage(
  currentPage: number,
  pageSize: number,
  status?: FinanceApi.DepositStatus,
) {
  return requestClient.post<PageResult<FinanceApi.Deposit>>('/deposit/page', {
    currentPage,
    pageSize,
    status,
  });
}

export function getDeposit(transactionNo: string) {
  return requestClient.post<FinanceApi.Deposit>(
    `/deposit/info/${encodeURIComponent(transactionNo)}`,
  );
}

/** 未足额充值已有的收银台地址；符合继续支付条件的 PAID 充值也可使用，不新建支付交易。 */
export function continueDeposit(transactionNo: string) {
  return requestClient.post<{
    /** 可以重新打开的原收银台地址。 */
    checkoutUrl: string;
  }>(`/deposit/continue/${encodeURIComponent(transactionNo)}`);
}

export function getPaymentBankPage(
  currentPage: number,
  pageSize: number,
  name?: string,
  signal?: AbortSignal,
) {
  return requestClient.post<PageResult<FinanceApi.PaymentBank>>(
    '/payment-bank/enabled/page',
    { currentPage, name, pageSize },
    { signal },
  );
}

export function getWithdrawalAccount() {
  return requestClient.post<FinanceApi.WithdrawalAccount | null>(
    '/withdrawal-account/query',
  );
}

/** 客户首次绑定提现银行账户的输入；必须校验共享支付密码，不提供解绑或覆盖流程。 */
type WithdrawalAccountInput = {
  /** 共享的六位数字支付密码；与登录密码独立。 */
  paymentPassword: string;
} & Pick<
  FinanceApi.WithdrawalAccount,
  'accountHolder' | 'accountNumber' | 'paymentBankId'
>;

export function bindWithdrawalAccount(data: WithdrawalAccountInput) {
  return requestClient.post<null>('/withdrawal-account/bind', data);
}

export function getWithdrawalConfig() {
  return requestClient.post<FinanceApi.WithdrawalConfig>('/withdrawal/config');
}

/** 当前客户提交整 NGN 提现的输入；服务端校验支付密码、购买资格、账户、时段和余额。 */
export function submitWithdrawal(data: {
  /** 申请提现并冻结的完整金额，整 NGN 金额，以十进制字符串传输，服务端从中扣手续费。 */
  amount: string;
  /** 共享的六位数字支付密码；与登录密码独立。 */
  paymentPassword: string;
}) {
  return requestClient.post<FinanceApi.Withdrawal>('/withdrawal/submit', data);
}

export function getWithdrawalPage(
  currentPage: number,
  pageSize: number,
  statuses?: readonly FinanceApi.WithdrawalStatus[],
) {
  return requestClient.post<PageResult<FinanceApi.Withdrawal>>(
    '/withdrawal/page',
    { currentPage, pageSize, statuses },
  );
}

export function getWithdrawal(id: string) {
  return requestClient.post<FinanceApi.Withdrawal>(
    `/withdrawal/info/${encodeURIComponent(id)}`,
  );
}

export function getCustomerLedgerPage(data: FinanceApi.LedgerQuery) {
  return requestClient.post<PageResult<FinanceApi.LedgerEntry>>(
    '/customer-ledger/page',
    data,
  );
}
