import type { PageResult } from './customer';
import type { Weekday } from './schedule';
import type { VipLevelProgress } from './vip-level';

import { requestClient } from '#/api/request';

export const ProductStatuses = ['DISABLED', 'ENABLED'] as const;
export const ProductOrderStatuses = ['EXPIRED', 'IN_PROGRESS'] as const;
export const ProductLedgerTypes = [
  'EARNING',
  'TRANSFER_IN',
  'TRANSFER_OUT',
] as const;

export type ProductStatus = (typeof ProductStatuses)[number];
export type ProductOrderStatus = (typeof ProductOrderStatuses)[number];
export type ProductLedgerType = (typeof ProductLedgerTypes)[number];

export interface Product {
  amount: string;
  categoryCode: string;
  categoryId: string;
  categoryName: string;
  id: string;
  image: string;
  imageUrl: string;
  maxActiveOrders: number;
  name: string;
  periodDays: number;
  priority: number;
  status: ProductStatus;
}

export interface ProductOrder {
  amount: string;
  completedDays: number;
  createTime: string;
  earnedAmount: string;
  earningBalance: string;
  endTime: string;
  id: string;
  lastEarning: string;
  lastEarningDate: null | string;
  orderNo: string;
  product: Product;
  startTime: string;
  status: ProductOrderStatus;
}

export interface ProductLedgerEntry {
  amount: string;
  createTime: string;
  id: string;
  orderId: string;
  orderNo: string;
  product: Product;
  type: ProductLedgerType;
  vipBonusAmount: string;
  workDate: null | string;
}

export interface ProductOrderBalance {
  earningBalance: string;
  orderId: string;
  orderNo: string;
}

export interface ProductCustomerSummary {
  activeOrderCount: number;
  earnedAmount: string;
  earningBalance: string;
  productId: string;
  withdrawableOrders: ProductOrderBalance[];
  workCompletedToday: boolean;
  yesterdayEarnings: string;
}

export interface ProductPurchaseResult
  extends Pick<VipLevelProgress, 'vipExperience' | 'vipLevel'>, ProductOrder {
  earnedExperience: string;
  previousVipLevel: number;
}

export interface ProductWorkResult {
  completedOrderCount: number;
  totalEarnings: string;
}

export interface WorkConfig {
  allowedWeekdays: Weekday[];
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

export function purchaseProduct(params: {
  paymentPassword: string;
  productId: string;
}) {
  return requestClient.post<ProductPurchaseResult>(
    '/market/order/purchase',
    params,
  );
}

export function completeWork(productId: string) {
  return requestClient.post<ProductWorkResult>(
    '/market/product/complete-work',
    {
      productId,
    },
  );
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

export function getProductOrderPage(
  params: { currentPage?: number; pageSize?: number } = {},
) {
  return requestClient.post<PageResult<ProductOrder>>('/market/order/page', {
    currentPage: 1,
    pageSize: 100,
    ...params,
  });
}

export function getProductLedgerEntryPage(
  params: {
    currentPage?: number;
    orderId?: string;
    pageSize?: number;
    productId?: string;
    type?: ProductLedgerType;
  } = {},
) {
  return requestClient.post<PageResult<ProductLedgerEntry>>(
    '/market/ledger/page',
    { currentPage: 1, pageSize: 100, ...params },
  );
}
