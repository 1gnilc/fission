import type { WithdrawalApi } from '#/api/finance';

/** 打开提现操作抽屉时观察到的业务摘要；transactionNo 用于防止操作串到更新后的转账尝试。 */
type WithdrawalSummary = Pick<
  WithdrawalApi.WithdrawalRecord,
  'amount' | 'id' | 'transactionNo'
>;

/** 要求必填原因的提现拒绝或终止确认抽屉输入。 */
export interface ReasonConfirmationData {
  /** 打开抽屉时的提现摘要快照。 */
  withdrawal: WithdrawalSummary;
  /** 已本地化的操作标题。 */
  title: string;
  /** 展示给操作者的余额及状态影响说明。 */
  impact: string;
  /** 必填原因输入框的本地化标签。 */
  reasonLabel: string;
  /** 以非空原因执行已选拒绝或终止操作。 */
  submit: (reason: string) => Promise<unknown>;
}

/** 人工核对当前转账尝试成功或失败的抽屉输入。 */
export interface TransferReconciliationData {
  /** 打开抽屉时观察到的提现和转账尝试摘要；提交使用该编号校验目标。 */
  withdrawal: WithdrawalSummary;
  /** 已本地化的对账标题。 */
  title: string;
  /** 展示本次对账对提现及余额的影响。 */
  impact: string;
  /** 提交成功或失败对账；说明可为空，空白按 null 传输。 */
  submit: (reason: null | string) => Promise<unknown>;
}

/** 人工确认目标转账尝试已被接收的抽屉输入，不建立最终支付成功事实。 */
export interface TransferAcknowledgementData {
  /** 打开抽屉时观察到的提现及当前转账尝试摘要。 */
  withdrawal: WithdrawalSummary;
}

/** 对观察到的失败转账尝试发起后续重试的抽屉输入。 */
export interface TransferRetryData {
  /** 目标提现和必须存在的已观察交易编号，避免重试操作落到更新后的尝试。 */
  withdrawal: {
    /** 打开抽屉时观察到的当前尝试编号；提交为 expectedTransactionNo 进行并发校验。 */
    transactionNo: string;
  } & WithdrawalSummary;
}

/** 编辑提现内部备注的抽屉输入，与完成原因分别维护。 */
export interface RemarkData {
  /** 提现摘要与当前内部备注。 */
  withdrawal: Pick<WithdrawalApi.WithdrawalRecord, 'remark'> &
    WithdrawalSummary;
}

/** 打开提现详情抽屉的业务定位输入。 */
export interface WithdrawalDetailData {
  /** 待查看的提现业务记录 ID，不是转账交易编号。 */
  withdrawalId: string;
}

/** 提现收款人编辑抽屉输入，沿用该提现自身的银行账户快照。 */
export type RecipientData = Pick<
  WithdrawalApi.WithdrawalRecord,
  'accountHolder' | 'accountNumber' | 'id' | 'paymentBankId'
>;

/** 为已审核提现选择渠道发起转账的抽屉输入。 */
export type TransferInitiationData = Pick<
  WithdrawalApi.WithdrawalRecord,
  'accountHolder' | 'accountNumber' | 'amount' | 'bankName' | 'id'
>;
