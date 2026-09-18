import type { PageParams, PageResult } from '#/api/types';

import { requestClient } from '#/api/request';

export namespace LedgerApi {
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

  /** 客户可用余额变动方向：收入增加余额，支出扣减余额。 */
  export type LedgerDirection = (typeof LedgerDirections)[number];

  /** 客户余额流水业务类型，涵盖充值、赠金、提现冻结与释放、奖励、处罚和产品资金流动。 */
  export type LedgerType = (typeof LedgerTypes)[number];

  /** 不可变的客户余额变动证据；与可用余额快照在同一事务中更新。 */
  export interface LedgerEntry {
    /** 本次余额变动的正数绝对值，NGN 十进制字符串，输出至少两位小数，增减由 direction 表达。 */
    amount: string;
    /** 变动后可用余额，NGN 十进制字符串，输出至少两位小数。 */
    balanceAfter: string;
    /** 变动前可用余额，NGN 十进制字符串，输出至少两位小数。 */
    balanceBefore: string;
    /** 记录创建时间，ISO 8601 UTC 时间。 */
    createTime: string;
    /** 客户 ID，以十进制字符串传输。 */
    customerId: string;
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode: string;
    /** 余额变动方向：INCOME 增加，EXPENSE 扣减。 */
    direction: LedgerDirection;
    /** 记录 ID，以十进制字符串传输。 */
    id: string;
    /** 客户昵称。 */
    nickname: string;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone: string;
    /**
     * 业务引用：充值、赠金及推荐奖励使用充值 ID，提现使用提现 ID，产品购买和收益转入使用产品流水 ID。
     * 注册赠金使用客户 ID，人工奖罚使用随机操作编号；不作为通用幂等键。
     */
    ref: string;
    /** 内部操作备注；未填写时为 null。 */
    remark: null | string;
    /** 触发本次可用余额变动的业务类型。 */
    type: LedgerType;
  }

  /** 客户余额流水可选筛选条件。 */
  export interface LedgerQuery extends PageParams {
    /** 金额上限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
    amountMax?: string;
    /** 金额下限，NGN 十进制字符串，最多两位有效小数；省略时不限定。 */
    amountMin?: string;
    /** 创建时间起点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    createdFrom?: string;
    /** 创建时间终点，ISO 8601 UTC 时间，包含该瞬间；省略时不限定。 */
    createdTo?: string;
    /** 国际电话区号，不含 +；与本地手机号共同构成客户身份。 */
    dialCode?: string;
    /** 按余额增减方向筛选；省略时不限定。 */
    direction?: LedgerDirection;
    /** 本地手机号，与国际电话区号共同构成客户身份。 */
    phone?: string;
    /** 按关联业务标识筛选；省略时不限定。 */
    ref?: string;
    /** 按余额流水业务类型筛选；省略时不限定。 */
    type?: LedgerType;
  }
}

export function getAdminLedgerPage(data: LedgerApi.LedgerQuery) {
  return requestClient.post<PageResult<LedgerApi.LedgerEntry>>(
    '/customer-ledger-admin/page',
    data,
  );
}
