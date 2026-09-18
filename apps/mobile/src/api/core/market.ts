import type { Weekday } from './schedule';

import type { PageResult } from '#/api/pagination';

import { requestClient } from '#/api/request';

/** 收益产品状态：ENABLED 允许新购买，DISABLED 停止新购买；已有订单的收益处理不由此状态阻断。 */
export const ProductStatuses = ['DISABLED', 'ENABLED'] as const;
/** 收益产品订单展示状态：IN_PROGRESS 表示尚未到期，EXPIRED 表示当前时间已达到到期时间。 */
export const ProductOrderStatuses = ['EXPIRED', 'IN_PROGRESS'] as const;
/** 收益产品订单流水类型：EARNING 工作收益，TRANSFER_IN 本金转入，TRANSFER_OUT 收益转出。 */
export const ProductLedgerTypes = [
  'EARNING',
  'TRANSFER_IN',
  'TRANSFER_OUT',
] as const;

/** 收益产品启用状态，禁用会阻止后续购买。 */
export type ProductStatus = (typeof ProductStatuses)[number];
/** 收益产品订单时间状态：进行中或已过期，过期订单仍可转出剩余收益。 */
export type ProductOrderStatus = (typeof ProductOrderStatuses)[number];
/** 产品资金流水类型：工作收益、本金转入或收益转出。 */
export type ProductLedgerType = (typeof ProductLedgerTypes)[number];

/** 当前收益产品资料，订单查询中也使用当前产品展示信息。 */
export interface Product {
  /** 产品购买本金，NGN 十进制字符串，输出至少两位小数，不可通过收益转出取回。 */
  amount: string;
  /** 收益产品分类的业务编码。 */
  categoryCode: string;
  /** 收益产品分类 ID，以十进制字符串传输。 */
  categoryId: string;
  /** 收益产品分类名称。 */
  categoryName: string;
  /** 产品默认每日收益率，百分数的十进制字符串，例如 1.00 表示 1%；客户覆盖值可替代该值参与收益计算。 */
  dailyEarningRate: string;
  /** 记录 ID，以十进制字符串传输。 */
  id: string;
  /** 受管图片对象键。 */
  imageObjectKey: string;
  /** 图片访问地址。 */
  imageUrl: string;
  /** 产品等级，与推荐层级无关。 */
  level: number;
  /** 名称。 */
  name: string;
  /** 购买后订单持续天数；非工作日仍消耗期限。 */
  periodDays: number;
  /** 产品是否启用。 */
  status: ProductStatus;
}

/** 客户收益产品订单及领取进度；订单本金与收益余额分别维护。 */
export interface ProductOrder {
  /** 产品购买本金，NGN 十进制字符串，输出至少两位小数，不可通过收益转出取回。 */
  amount: string;
  /** 已领取工作收益的日期数量，不是已过去的自然天数。 */
  completedDays: number;
  /** 记录创建时间，ISO 8601 UTC 时间。 */
  createTime: string;
  /** 累计已产生的收益，NGN 十进制字符串，输出至少两位小数，包含已经转出的收益，不含本金。 */
  earnedAmount: string;
  /** 尚未转出的收益余额，NGN 十进制字符串，输出至少两位小数，不含订单本金。 */
  earningBalance: string;
  /** 订单结束时间，ISO 8601 UTC 时间。 */
  endTime: string;
  /** 记录 ID，以十进制字符串传输。 */
  id: string;
  /** 最近一次工作收益，NGN 十进制字符串，输出至少两位小数；尚未领取时为零。 */
  lastEarning: string;
  /** 最近一次领取收益的工作日期，工作配置时区中的 yyyy-MM-dd；尚未领取时为 null。 */
  lastEarningDate: null | string;
  /** 收益产品订单编号。 */
  orderNo: string;
  /** 订单关联的当前产品资料，不是完整的历史产品快照。 */
  product: Product;
  /** 订单开始时间，ISO 8601 UTC 时间。 */
  startTime: string;
  /** 当前瞬间早于 endTime 时为 IN_PROGRESS，到达或超过 endTime 时为 EXPIRED。 */
  status: ProductOrderStatus;
}

/** 单个产品订单的不可变资金证据，与客户余额流水分别保存。 */
export interface ProductLedgerEntry {
  /** 本次产品资金流动的正数绝对值，NGN 十进制字符串，输出至少两位小数，流向由 type 决定。 */
  amount: string;
  /** 记录创建时间，ISO 8601 UTC 时间。 */
  createTime: string;
  /** 记录 ID，以十进制字符串传输。 */
  id: string;
  /** 流水保存的产品等级，不是推荐关系层级。 */
  level: number;
  /** 收益产品订单 ID，以十进制字符串传输。 */
  orderId: string;
  /** 收益产品订单编号。 */
  orderNo: string;
  /** 订单关联的当前产品资料，不是完整的历史产品快照。 */
  product: Product;
  /** 本金转入、工作收益或收益转出。 */
  type: ProductLedgerType;
  /** 收益对应的工作日期，工作配置时区中的 yyyy-MM-dd；非工作收益流水为 null。 */
  workDate: null | string;
}

/** 仍有可转出收益的产品订单摘要。 */
export interface ProductOrderBalance {
  /** 尚未转出的收益余额，NGN 十进制字符串，输出至少两位小数，不含订单本金。 */
  earningBalance: string;
  /** 收益产品订单 ID，以十进制字符串传输。 */
  orderId: string;
  /** 收益产品订单编号。 */
  orderNo: string;
}

/** 当前客户按产品汇总的所有订单收益与进行中订单。 */
export interface ProductCustomerSummary {
  /** 当前进行中的产品订单 ID；没有进行中的订单时为 null。 */
  activeOrderId: null | string;
  /** 累计已产生的收益，NGN 十进制字符串，输出至少两位小数，包含已经转出的收益，不含本金。 */
  earnedAmount: string;
  /** 尚未转出的收益余额，NGN 十进制字符串，输出至少两位小数，不含订单本金。 */
  earningBalance: string;
  /** 收益产品 ID，以十进制字符串传输。 */
  productId: string;
  /** 收益余额为正的订单列表，包含仍有可转收益的过期订单。 */
  withdrawableOrders: ProductOrderBalance[];
  /** 当前进行中订单最近工作日期不早于今天时为 true；今天按工作时区计算，时区回退也不会重复领取。 */
  workCompletedToday: boolean;
  /** 按工作配置时区统计的昨日工作收益，NGN 十进制字符串，输出至少两位小数。 */
  yesterdayEarnings: string;
}

/** 当前工作星期配置及此刻能否完成工作的结果。 */
export interface WorkConfig {
  /** 允许完成工作的星期集合；空集合表示暂停工作。 */
  allowedWeekdays: Weekday[];
  /** 当前工作配置时区的星期是否允许完成工作。 */
  workAllowed: boolean;
}

export function getProductList() {
  return requestClient.post<Product[]>('/market/product/list');
}

export function getProductSummaryList() {
  return requestClient.post<ProductCustomerSummary[]>(
    '/market/product/summary',
  );
}

export function getWorkConfig() {
  return requestClient.post<WorkConfig>('/market/work/config');
}

export function purchaseProduct(productId: string, paymentPassword: string) {
  return requestClient.post<ProductOrder>('/market/order/purchase', {
    paymentPassword,
    productId,
  });
}

export function completeWork(orderId: string) {
  return requestClient.post<ProductOrder>('/market/order/complete-work', {
    orderId,
  });
}

export function transferProductEarnings(
  orderId: string,
  amount: string,
  paymentPassword: string,
) {
  return requestClient.post<null>('/market/order/transfer-out', {
    amount,
    orderId,
    paymentPassword,
  });
}

/** 当前客户产品订单的分页输入；省略时本地默认第 1 页、每页 100 条。 */
export function getProductOrderPage(
  params: {
    /** 页码，从 1 开始。 */
    currentPage?: number;
    /** 每页记录数。 */
    pageSize?: number;
  } = {},
) {
  return requestClient.post<PageResult<ProductOrder>>('/market/order/page', {
    currentPage: 1,
    pageSize: 100,
    ...params,
  });
}

/** 当前客户产品流水分页输入；省略页码和页大小时默认第 1 页、每页 100 条。 */
export function getProductLedgerEntryPage(
  params: {
    /** 页码，从 1 开始。 */
    currentPage?: number;
    /** 可选的产品订单 ID 筛选；省略时不限定。 */
    orderId?: string;
    /** 每页记录数。 */
    pageSize?: number;
    /** 可选的收益产品 ID 筛选；省略时不限定。 */
    productId?: string;
    /** 可选的产品资金流水类型；省略时不限定。 */
    type?: ProductLedgerType;
  } = {},
) {
  return requestClient.post<PageResult<ProductLedgerEntry>>(
    '/market/ledger/page',
    { currentPage: 1, pageSize: 100, ...params },
  );
}
