import type { Weekday } from './schedule';

import type { PageResult } from '#/api/pagination';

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
  dailyEarningRate: string;
  id: string;
  imageObjectKey: string;
  imageUrl: string;
  level: number;
  name: string;
  periodDays: number;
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
  level: number;
  orderId: string;
  orderNo: string;
  product: Product;
  type: ProductLedgerType;
  workDate: null | string;
}

export interface ProductOrderBalance {
  earningBalance: string;
  orderId: string;
  orderNo: string;
}

export interface ProductCustomerSummary {
  activeOrderId: null | string;
  earnedAmount: string;
  earningBalance: string;
  productId: string;
  withdrawableOrders: ProductOrderBalance[];
  workCompletedToday: boolean;
  yesterdayEarnings: string;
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
